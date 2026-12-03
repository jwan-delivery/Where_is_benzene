const { test } = require("node:test");
const assert = require("node:assert/strict");
const {
  processQueryInPages,
  createDeletionAlias,
  buildPhoneShareRevocationPatch,
  buildDeletedReportPatch,
  buildDeletedLedgerPatch,
  buildDeletedReportFlagPatch,
} = require("./deletionHelpers");

class FakeQuery {
  constructor(docs, cursorId = null, pageSize = Infinity) {
    this.docs = docs.slice().sort((a, b) => a.id.localeCompare(b.id));
    this.cursorId = cursorId;
    this.pageSize = pageSize;
  }

  startAfter(cursor) {
    return new FakeQuery(this.docs, cursor.id, this.pageSize);
  }

  limit(size) {
    return new FakeQuery(this.docs, this.cursorId, size);
  }

  async get() {
    const startIndex = this.cursorId
      ? this.docs.findIndex((doc) => doc.id === this.cursorId) + 1
      : 0;
    return {
      docs: this.docs.slice(startIndex, startIndex + this.pageSize),
    };
  }
}

test("processQueryInPages visits every document exactly once across multiple pages", async () => {
  const docs = ["a", "b", "c", "d", "e"].map((id) => ({ id }));
  const visited = [];
  const pageSizes = [];

  const count = await processQueryInPages(
    new FakeQuery(docs),
    2,
    async (page) => {
      pageSizes.push(page.length);
      visited.push(...page.map((doc) => doc.id));
    },
  );

  assert.equal(count, 5);
  assert.deepEqual(visited, ["a", "b", "c", "d", "e"]);
  assert.deepEqual(pageSizes, [2, 2, 1]);
});

test("processQueryInPages handles an empty query", async () => {
  let calls = 0;
  const count = await processQueryInPages(new FakeQuery([]), 20, async () => {
    calls += 1;
  });

  assert.equal(count, 0);
  assert.equal(calls, 0);
});

test("processQueryInPages rejects unsafe Firestore batch sizes", async () => {
  await assert.rejects(
    () => processQueryInPages(new FakeQuery([]), 500, async () => {}),
    /pageSize/,
  );
});

test("deletion aliases are stable, opaque and do not contain the original UID", () => {
  const alias = createDeletionAlias("firebase-user-123");
  assert.equal(alias, createDeletionAlias("firebase-user-123"));
  assert.match(alias, /^deleted_[a-f0-9]{24}$/);
  assert.equal(alias.includes("firebase-user-123"), false);
});

test("phone sharing revocation anonymizes the deleted user and keeps the other consent", () => {
  const patch = buildPhoneShareRevocationPatch(
    {
      phoneShareConsent: {
        "deleted-user": "APPROVED",
        "other-user": "APPROVED",
      },
      participantNames: {
        "deleted-user": "الاسم القديم",
        "other-user": "مستخدم آخر",
      },
      initiatorId: "deleted-user",
      recipientId: "other-user",
      lastSenderId: "deleted-user",
      lastMessage: "رسالة خاصة",
    },
    "deleted-user",
    "deleted_aaaaaaaaaaaaaaaaaaaaaaaa",
  );

  assert.deepEqual(patch.phoneShareConsent, {
    "deleted-user": "DECLINED",
    "other-user": "APPROVED",
  });
  assert.deepEqual(patch.participantNames, {
    "deleted-user": "مستخدم محذوف",
    "other-user": "مستخدم آخر",
  });
  assert.equal(patch.initiatorId, "deleted_aaaaaaaaaaaaaaaaaaaaaaaa");
  assert.equal(patch.recipientId, "other-user");
  assert.equal(patch.lastSenderId, "deleted_aaaaaaaaaaaaaaaaaaaaaaaa");
  assert.equal(patch.lastMessage, "تم حذف حساب أحد المشاركين");
});

test("deleted report data is de-identified", () => {
  assert.deepEqual(buildDeletedReportPatch("deleted_123456789012345678901234"), {
    userId: "deleted_123456789012345678901234",
    authorName: "مستخدم محذوف",
    authorPhotoUrl: null,
  });
});

test("deleted ledger references are pseudonymized while financial fields remain untouched", () => {
  const patch = buildDeletedLedgerPatch(
    {
      userId: "deleted-user",
      relatedUserId: "other-user",
      amountSdg: 1500,
      note: "تواصل خاص مع مستخدم",
    },
    "deleted-user",
    "deleted_aaaaaaaaaaaaaaaaaaaaaaaa",
  );

  assert.deepEqual(patch, {
    userId: "deleted_aaaaaaaaaaaaaaaaaaaaaaaa",
    note: "سجل محاسبي محفوظ بعد حذف الحساب",
  });

  const relatedPatch = buildDeletedLedgerPatch(
    { userId: "other-user", relatedUserId: "deleted-user", relatedUserName: "الاسم" },
    "deleted-user",
    "deleted_aaaaaaaaaaaaaaaaaaaaaaaa",
  );
  assert.deepEqual(relatedPatch, {
    note: "سجل محاسبي محفوظ بعد حذف الحساب",
    relatedUserId: "deleted_aaaaaaaaaaaaaaaaaaaaaaaa",
    relatedUserName: "مستخدم محذوف",
  });
});

test("report flag identity is de-identified", () => {
  assert.deepEqual(buildDeletedReportFlagPatch("deleted_aaaaaaaaaaaaaaaaaaaaaaaa"), {
    reporterId: "deleted_aaaaaaaaaaaaaaaaaaaaaaaa",
    reporterName: "مستخدم محذوف",
  });
});
