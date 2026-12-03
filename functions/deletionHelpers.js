const crypto = require("node:crypto");

/**
 * Process Firestore query results page-by-page without silently truncating cleanup.
 * The cursor is the last DocumentSnapshot from the previous page.
 */
async function processQueryInPages(query, pageSize, processPage) {
  if (!Number.isInteger(pageSize) || pageSize < 1 || pageSize > 450) {
    throw new RangeError("pageSize must be an integer between 1 and 450");
  }
  if (typeof processPage !== "function") {
    throw new TypeError("processPage must be a function");
  }

  let cursor = null;
  let processed = 0;

  while (true) {
    let pageQuery = query;
    if (cursor) pageQuery = pageQuery.startAfter(cursor);

    const snapshot = await pageQuery.limit(pageSize).get();
    const docs = snapshot.docs || [];
    if (docs.length === 0) break;

    await processPage(docs);
    processed += docs.length;

    if (docs.length < pageSize) break;
    const nextCursor = docs[docs.length - 1];
    if (cursor && nextCursor.id === cursor.id) {
      throw new Error("Firestore pagination cursor did not advance");
    }
    cursor = nextCursor;
  }

  return processed;
}

function createDeletionAlias(uid) {
  if (typeof uid !== "string" || uid.trim().length === 0) {
    throw new TypeError("uid is required");
  }
  const digest = crypto.createHash("sha256").update(uid).digest("hex").slice(0, 24);
  return `deleted_${digest}`;
}

/**
 * Revoke the deleted participant's consent and remove their visible identity
 * from a chat. The server caller deletes both phone-exchange documents.
 */
function buildPhoneShareRevocationPatch(chatData, uid, deletionAlias = createDeletionAlias(uid)) {
  const data = chatData || {};
  const patch = {
    phoneShareConsent: {
      ...(data.phoneShareConsent || {}),
      [uid]: "DECLINED",
    },
    participantNames: {
      ...(data.participantNames || {}),
      [uid]: "مستخدم محذوف",
    },
    initiatorId: data.initiatorId === uid ? deletionAlias : data.initiatorId,
    recipientId: data.recipientId === uid ? deletionAlias : data.recipientId,
  };

  if (data.lastSenderId === uid) {
    patch.lastSenderId = deletionAlias;
    patch.lastMessage = "تم حذف حساب أحد المشاركين";
  }
  return patch;
}

function buildDeletedReportPatch(deletionAlias) {
  return {
    userId: deletionAlias,
    authorName: "مستخدم محذوف",
    authorPhotoUrl: null,
  };
}

function buildDeletedLedgerPatch(entry, uid, deletionAlias) {
  const data = entry || {};
  const patch = {
    note: "سجل محاسبي محفوظ بعد حذف الحساب",
  };
  if (data.userId === uid) patch.userId = deletionAlias;
  if (data.relatedUserId === uid) {
    patch.relatedUserId = deletionAlias;
    patch.relatedUserName = "مستخدم محذوف";
  }
  return patch;
}

function buildDeletedReportFlagPatch(deletionAlias) {
  return {
    reporterId: deletionAlias,
    reporterName: "مستخدم محذوف",
  };
}

module.exports = {
  processQueryInPages,
  createDeletionAlias,
  buildPhoneShareRevocationPatch,
  buildDeletedReportPatch,
  buildDeletedLedgerPatch,
  buildDeletedReportFlagPatch,
};
