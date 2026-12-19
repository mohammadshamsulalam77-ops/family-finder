const { initializeApp } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");
const { onCall, HttpsError } = require("firebase-functions/v2/https");

initializeApp();

const db = getFirestore();

function requireAuth(request) {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Sign in required");
  }
  return request.auth;
}

function cleanText(value) {
  return typeof value === "string" ? value.trim() : "";
}

async function findLink(firstUid, secondUid) {
  const first = await db.doc(`familyLinks/${firstUid}_${secondUid}`).get();
  if (first.exists) return first;
  const second = await db.doc(`familyLinks/${secondUid}_${firstUid}`).get();
  return second.exists ? second : null;
}

async function requireAcceptedLink(authUid, otherUid) {
  const link = await findLink(authUid, otherUid);
  const data = link && link.data;
  if (
    !data ||
    data.status !== "accepted" ||
    !Array.isArray(data.memberIds) ||
    !data.memberIds.includes(authUid) ||
    !data.memberIds.includes(otherUid)
  ) {
    throw new HttpsError("permission-denied", "You are not connected");
  }
  return link;
}

async function getToken(uid) {
  const snapshot = await db.doc(`fcmTokens/${uid}`).get();
  return snapshot.exists ? snapshot.data.token : null;
}

async function sendDataMessage(token, data) {
  return getMessaging().send({ token, data });
}

exports.addFamilyMember = onCall(async (request) => {
  const auth = requireAuth(request);
  const email = cleanText(request.data.email).toLowerCase();
  if (!email.includes("@")) {
    throw new HttpsError("invalid-argument", "A valid email is required");
  }
  if (email === (auth.token.email || "").toLowerCase()) {
    throw new HttpsError("invalid-argument", "You cannot invite yourself");
  }

  let target;
  try {
    target = await getAuth().getUserByEmail(email);
  } catch (error) {
    if (error.code === "auth/user-not-found") {
      throw new HttpsError("not-found", "No account exists for this email");
    }
    throw error;
  }

  const caller = await getAuth().getUser(auth.uid);
  const existing = await findLink(auth.uid, target.uid);
  if (existing && ["pending", "accepted"].includes(existing.data.status)) {
    throw new HttpsError("already-exists", "An invitation or connection already exists");
  }

  const linkRef = existing ? existing.ref : db.doc(`familyLinks/${auth.uid}_${target.uid}`);
  const link = {
    memberIds: [auth.uid, target.uid],
    requestedBy: auth.uid,
    addresseeUid: target.uid,
    status: "pending",
    requestedByName: caller.displayName || caller.email || "Family member",
    requestedByEmail: caller.email || "",
    addresseeName: target.displayName || target.email || "Family member",
    addresseeEmail: target.email || email,
    createdAt: FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp()
  };
  await linkRef.set(link);

  const token = await getToken(target.uid);
  if (token) {
    try {
      await sendDataMessage(token, {
        type: "invitation",
        fromName: link.requestedByName,
        linkId: linkRef.id
      });
    } catch (error) {
      console.error("Invitation push failed", error);
    }
  }

  return { ok: true, linkId: linkRef.id };
});

exports.respondToFamilyInvite = onCall(async (request) => {
  const auth = requireAuth(request);
  const linkId = cleanText(request.data.linkId);
  if (!linkId) {
    throw new HttpsError("invalid-argument", "linkId is required");
  }

  const linkRef = db.doc(`familyLinks/${linkId}`);
  const snapshot = await linkRef.get();
  if (!snapshot.exists) {
    throw new HttpsError("not-found", "Invitation not found");
  }
  const link = snapshot.data;
  if (link.addresseeUid !== auth.uid || link.status !== "pending") {
    throw new HttpsError("permission-denied", "Invitation cannot be changed");
  }

  await linkRef.update({
    status: request.data.accept === true ? "accepted" : "declined",
    updatedAt: FieldValue.serverTimestamp()
  });
  return { ok: true };
});

exports.removeFamilyMember = onCall(async (request) => {
  const auth = requireAuth(request);
  const linkId = cleanText(request.data.linkId);
  if (!linkId) {
    throw new HttpsError("invalid-argument", "linkId is required");
  }

  const linkRef = db.doc(`familyLinks/${linkId}`);
  const snapshot = await linkRef.get();
  if (!snapshot.exists) {
    throw new HttpsError("not-found", "Connection not found");
  }
  const link = snapshot.data;
  const isParticipant = Array.isArray(link.memberIds) && link.memberIds.includes(auth.uid);
  const canCancel = link.status === "pending" && link.requestedBy === auth.uid;
  if (!isParticipant || (link.status === "pending" && !canCancel)) {
    throw new HttpsError("permission-denied", "Connection cannot be removed");
  }

  await linkRef.update({
    status: "revoked",
    updatedAt: FieldValue.serverTimestamp()
  });
  return { ok: true };
});

exports.sendRing = onCall(async (request) => {
  const auth = requireAuth(request);
  const targetUid = cleanText(request.data.targetUid);
  if (!targetUid || targetUid === auth.uid) {
    throw new HttpsError("invalid-argument", "A valid targetUid is required");
  }

  await requireAcceptedLink(auth.uid, targetUid);
  const caller = await getAuth().getUser(auth.uid);
  const fromName = caller.displayName || caller.email || "Family member";
  const ringRef = db.collection("ringRequests").doc();
  await ringRef.set({
    targetUid,
    fromUid: auth.uid,
    fromName,
    status: "pending",
    createdAt: FieldValue.serverTimestamp()
  });

  const token = await getToken(targetUid);
  if (!token) {
    await ringRef.update({ status: "no-token" });
    return { sent: false, reason: "no-token" };
  }

  try {
    await sendDataMessage(token, {
      type: "ring",
      requestId: ringRef.id,
      fromUid: auth.uid,
      fromName
    });
    await ringRef.update({
      status: "sent",
      sentAt: FieldValue.serverTimestamp()
    });
    return { sent: true };
  } catch (error) {
    console.error("Ring push failed", error);
    await ringRef.update({ status: "failed" });
    if (
      error.code === "messaging/registration-token-not-registered" ||
      error.code === "messaging/invalid-registration-token"
    ) {
      await db.doc(`fcmTokens/${targetUid}`).delete().catch(() => {});
      return { sent: false, reason: "no-token" };
    }
    throw new HttpsError("internal", "Could not deliver the ring");
  }
});
