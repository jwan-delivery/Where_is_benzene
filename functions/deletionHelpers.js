/**
 * Process Firestore query results page-by-page without silently truncating cleanup.
 * The cursor is the last DocumentSnapshot from the previous page, so this also works
 * when the callback updates documents without changing the query filters.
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

/**
 * Revoke a deleted participant's phone sharing in the same chat update that
 * replaces their visible name. The caller also deletes phone_exchange/{uid}.
 */
function buildPhoneShareRevocationPatch(chatData, uid) {
  const data = chatData || {};
  return {
    phoneShareConsent: {
      ...(data.phoneShareConsent || {}),
      [uid]: "DECLINED",
    },
    participantNames: {
      ...(data.participantNames || {}),
      [uid]: "مستخدم محذوف",
    },
  };
}

module.exports = {
  processQueryInPages,
  buildPhoneShareRevocationPatch,
};
