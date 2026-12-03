const { test } = require("node:test");
const assert = require("node:assert/strict");
const {
  processQueryInPages,
  buildPhoneShareRevocationPatch,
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

test("phone sharing revocation preserves the other participant's consent and anonymizes the deleted user", () => {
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
    },
    "deleted-user",
  );

  assert.deepEqual(patch.phoneShareConsent, {
    "deleted-user": "DECLINED",
    "other-user": "APPROVED",
  });
  assert.deepEqual(patch.participantNames, {
    "deleted-user": "مستخدم محذوف",
    "other-user": "مستخدم آخر",
  });
});
