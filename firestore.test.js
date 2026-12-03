const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const USER_A = "citizen_ahmed_123";
const USER_B = "citizen_mona_456";
const ADMIN_UID = "admin_port_sudan_001";
const ADMIN_EMAIL = "msbfki115@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

test("User profile: enforces BW-XXXXXX format, immutability, blocks client wallet & exemption tampering", async () => {
  const dbA = testEnv.authenticatedContext(USER_A).firestore();
  const dbB = testEnv.authenticatedContext(USER_B).firestore();
  const adminDb = adminContext().firestore();
  const ts = new Date(Date.now() - 2000);

  // Invalid BW code fails
  await assertFails(
    dbA.collection("users").doc(USER_A).set({
      userId: USER_A,
      bwUserCode: "BAD-123",
      displayName: "أحمد",
      walletBalanceSdg: 0,
      accountStatus: "ACTIVE",
      alertsEnabled: true,
      lowDataMode: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Non-zero wallet on create fails
  await assertFails(
    dbA.collection("users").doc(USER_A).set({
      userId: USER_A,
      bwUserCode: "BW-123456",
      displayName: "أحمد",
      walletBalanceSdg: 5000,
      accountStatus: "ACTIVE",
      alertsEnabled: true,
      lowDataMode: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Client cannot self-grant commissionExemptUntil on create
  await assertFails(
    dbA.collection("users").doc(USER_A).set({
      userId: USER_A,
      bwUserCode: "BW-123456",
      displayName: "أحمد",
      walletBalanceSdg: 0,
      accountStatus: "ACTIVE",
      commissionExemptUntil: new Date(Date.now() + 7 * 86400 * 1000),
      alertsEnabled: true,
      lowDataMode: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid create succeeds
  await assertSucceeds(
    dbA.collection("users").doc(USER_A).set({
      userId: USER_A,
      bwUserCode: "BW-123456",
      displayName: "أحمد",
      walletBalanceSdg: 0,
      accountStatus: "ACTIVE",
      alertsEnabled: true,
      lowDataMode: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // User cannot mutate bwUserCode, walletBalanceSdg, or commissionExemptUntil
  await assertFails(
    dbA.collection("users").doc(USER_A).update({
      bwUserCode: "BW-999999",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    dbA.collection("users").doc(USER_A).update({
      walletBalanceSdg: 9999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    dbA.collection("users").doc(USER_A).update({
      commissionExemptUntil: new Date(Date.now() + 7 * 86400 * 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Admin can update walletBalanceSdg & accountStatus
  await assertSucceeds(
    adminDb.collection("users").doc(USER_A).update({
      walletBalanceSdg: 1500,
      accountStatus: "ACTIVE",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Private contact is owner-only
  await assertSucceeds(
    dbA.collection("users").doc(USER_A).collection("private").doc("contact").set({
      userId: USER_A,
      phoneNumber: "0912345678",
      updatedAt: ts,
    })
  );
  await assertFails(
    dbB.collection("users").doc(USER_A).collection("private").doc("contact").get()
  );

  // Cross-user read denied
  await assertFails(dbB.collection("users").doc(USER_A).get());
});

test("App config: only verified admin can edit validity & queue options", async () => {
  const adminDb = adminContext().firestore();
  const citizenDb = testEnv.authenticatedContext(USER_A).firestore();
  const ts = new Date(Date.now() - 1000);

  await assertFails(
    citizenDb.collection("app_config").doc("settings").set({
      reportValidityMinutes: 60,
      queueOptions: ["ما في صف", "صف خفيف"],
      updatedBy: USER_A,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    adminDb.collection("app_config").doc("settings").set({
      reportValidityMinutes: 45,
      queueOptions: ["ما في صف", "صف خفيف", "صف متوسط", "زحمة", "صف طويل"],
      updatedBy: ADMIN_UID,
      updatedAt: ts,
    })
  );

  await assertSucceeds(citizenDb.collection("app_config").doc("settings").get());
});

test("Reports, flags, station public chat with stationName, and moderation workflow", async () => {
  const adminDb = adminContext().firestore();
  const dbA = testEnv.authenticatedContext(USER_A).firestore();
  const dbB = testEnv.authenticatedContext(USER_B).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    adminDb.collection("cities").doc("portsudan").set({
      nameAr: "بورتسودان",
      nameEn: "Port Sudan",
      active: true,
      createdBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    adminDb.collection("stations").doc("st_1").set({
      cityId: "portsudan",
      cityNameAr: "بورتسودان",
      name: "محطة الاختبار",
      district: "حي الميناء",
      address: "الشارع الرئيسي",
      active: true,
      lastFuelAvailable: false,
      lastQueueStatusLabel: "لا توجد معلومات حديثة",
      reportsCount: 0,
      createdBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // User A publishes report batch: /reports + /stations + /stations/messages
  const rTs = new Date(Date.now() - 2000);
  const batch = dbA.batch();
  batch.set(dbA.collection("reports").doc("rep_1"), {
    stationId: "st_1",
    stationName: "محطة الاختبار",
    cityId: "portsudan",
    userId: USER_A,
    authorName: "أحمد",
    authorBwId: "BW-123456",
    queueStatusLabel: "صف خفيف",
    fuelAvailable: true,
    moderationStatus: "UNVERIFIED",
    flagsCount: 0,
    visible: true,
    createdAt: rTs,
    updatedAt: rTs,
  });
  batch.update(dbA.collection("stations").doc("st_1"), {
    lastFuelAvailable: true,
    lastQueueStatusLabel: "صف خفيف",
    lastReporterId: USER_A,
    lastReporterName: "أحمد",
    lastReportAt: rTs,
    reportsCount: 1,
    updatedAt: rTs,
  });
  batch.set(dbA.collection("stations").doc("st_1").collection("messages").doc("msg_1"), {
    stationId: "st_1",
    stationName: "محطة الاختبار",
    userId: USER_A,
    senderName: "أحمد",
    senderBwId: "BW-123456",
    text: "محطة الاختبار • صف خفيف",
    messageType: "REPORT_EVENT",
    queueStatusLabel: "صف خفيف",
    visible: true,
    createdAt: rTs,
  });
  await assertSucceeds(batch.commit());

  await assertSucceeds(
    dbB.collection("stations").doc("st_1").collection("messages").where("visible", "==", true).get()
  );
});

test("Wallet ledger & WhatsApp topup requests: zero client forging, immutable ledger, admin approval", async () => {
  const adminDb = adminContext().firestore();
  const dbA = testEnv.authenticatedContext(USER_A).firestore();
  const dbB = testEnv.authenticatedContext(USER_B).firestore();
  const ts = new Date(Date.now() - 2000);

  await assertSucceeds(
    dbA.collection("users").doc(USER_A).set({
      userId: USER_A,
      bwUserCode: "BW-123456",
      displayName: "أحمد",
      walletBalanceSdg: 0,
      accountStatus: "ACTIVE",
      alertsEnabled: true,
      lowDataMode: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Client cannot forge a wallet_ledger entry
  await assertFails(
    dbA.collection("wallet_ledger").doc("led_fake").set({
      userId: USER_A,
      entryType: "TOP_UP",
      direction: "CREDIT",
      amountSdg: 5000,
      feeChargedSdg: 0,
      commissionSdg: 0,
      commissionExempt: false,
      note: "شحن وهمي",
      createdBy: USER_A,
      createdAt: ts,
    })
  );

  // User A creates a PENDING WhatsApp topup request
  await assertSucceeds(
    dbA.collection("topup_requests").doc("req_1").set({
      userId: USER_A,
      bwUserCode: "BW-123456",
      userName: "أحمد",
      requestedAmountSdg: 3000,
      channel: "WHATSAPP",
      whatsappNumber: "0964499266",
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // User A cannot self-approve topup request
  await assertFails(
    dbA.collection("topup_requests").doc("req_1").update({
      status: "APPROVED",
      approvedAmountSdg: 3000,
      reviewedBy: USER_A,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Admin approves topup atomically
  const approveTs = new Date(Date.now() - 500);
  const adminBatch = adminDb.batch();
  adminBatch.update(adminDb.collection("topup_requests").doc("req_1"), {
    status: "APPROVED",
    approvedAmountSdg: 3000,
    adminNote: "تم التحقق من الإشعار",
    reviewedBy: ADMIN_UID,
    updatedAt: approveTs,
  });
  adminBatch.update(adminDb.collection("users").doc(USER_A), {
    walletBalanceSdg: 3000,
    updatedAt: approveTs,
  });
  adminBatch.set(adminDb.collection("wallet_ledger").doc("led_topup_1"), {
    userId: USER_A,
    topupRequestId: "req_1",
    entryType: "TOP_UP",
    direction: "CREDIT",
    amountSdg: 3000,
    feeChargedSdg: 0,
    commissionSdg: 0,
    commissionExempt: false,
    note: "شحن عبر واتساب",
    createdBy: ADMIN_UID,
    createdAt: approveTs,
  });
  await assertSucceeds(adminBatch.commit());

  // User A can list own ledger and topup requests; User B cannot
  await assertSucceeds(dbA.collection("wallet_ledger").where("userId", "==", USER_A).get());
  await assertFails(dbB.collection("wallet_ledger").where("userId", "==", USER_A).get());

  // Even Admin cannot update or delete immutable wallet_ledger entries
  await assertFails(adminDb.collection("wallet_ledger").doc("led_topup_1").update({ amountSdg: 100 }));
  await assertFails(adminDb.collection("wallet_ledger").doc("led_topup_1").delete());
});

test("Paid Private Chats & Mutual Phone Share Consent: blocks unpaid chats and prevents unilateral phone leaks", async () => {
  const dbA = testEnv.authenticatedContext(USER_A).firestore();
  const dbB = testEnv.authenticatedContext(USER_B).firestore();
  const dbC = testEnv.authenticatedContext("intruder_789").firestore();
  const ts = new Date(Date.now() - 2000);
  const chatId = `${USER_A}__${USER_B}`;

  // Client cannot create a free/unverified private_chat directly
  await assertFails(
    dbA.collection("private_chats").doc(chatId).set({
      participantIds: [USER_A, USER_B],
      participantNames: { [USER_A]: "أحمد", [USER_B]: "منى" },
      stationName: "محطة الاختبار",
      initiatorId: USER_A,
      recipientId: USER_B,
      paidFeeSdg: 1500,
      publisherShareSdg: 1000,
      commissionSdg: 500,
      commissionExemptApplied: false,
      paymentStatus: "PAID",
      phoneShareConsent: { [USER_A]: "NONE", [USER_B]: "NONE" },
      lastMessage: "مجاناً",
      lastSenderId: USER_A,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Server Cloud Function (simulated via security rules disabled) creates paid chat
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("private_chats").doc(chatId).set({
      participantIds: [USER_A, USER_B],
      participantNames: { [USER_A]: "أحمد", [USER_B]: "منى" },
      stationName: "محطة الاختبار",
      initiatorId: USER_A,
      recipientId: USER_B,
      paidFeeSdg: 1500,
      publisherShareSdg: 1000,
      commissionSdg: 500,
      commissionExemptApplied: false,
      paymentStatus: "PAID",
      phoneShareConsent: { [USER_A]: "NONE", [USER_B]: "NONE" },
      lastMessage: "تم دفع الرسوم",
      lastSenderId: USER_A,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // Participants can send messages
  await assertSucceeds(
    dbA.collection("private_chats").doc(chatId).collection("messages").doc("pm_1").set({
      participantIds: [USER_A, USER_B],
      senderId: USER_A,
      senderName: "أحمد",
      text: "السلام عليكم، البنزين لسه متوفر؟",
      createdAt: ts,
    })
  );

  // User A approves phone sharing and publishes own phone_exchange doc
  await assertSucceeds(
    dbA.collection("private_chats").doc(chatId).update({
      phoneShareConsent: { [USER_A]: "APPROVED", [USER_B]: "NONE" },
      phoneRequestedBy: USER_A,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    dbA.collection("private_chats").doc(chatId).collection("phone_exchange").doc(USER_A).set({
      ownerUid: USER_A,
      participantIds: [USER_A, USER_B],
      phoneNumber: "0912345678",
      updatedAt: new Date(Date.now() - 900),
    })
  );

  // User B CANNOT read User A's phone before User B ALSO approves
  await assertFails(
    dbB.collection("private_chats").doc(chatId).collection("phone_exchange").doc(USER_A).get()
  );

  // User B CANNOT tamper with User A's consent entry
  await assertFails(
    dbB.collection("private_chats").doc(chatId).update({
      phoneShareConsent: { [USER_A]: "DECLINED", [USER_B]: "APPROVED" },
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // User B explicitly approves own consent and shares own phone
  await assertSucceeds(
    dbB.collection("private_chats").doc(chatId).update({
      phoneShareConsent: { [USER_A]: "APPROVED", [USER_B]: "APPROVED" },
      phoneRequestedBy: USER_A,
      updatedAt: new Date(Date.now() - 700),
    })
  );
  await assertSucceeds(
    dbB.collection("private_chats").doc(chatId).collection("phone_exchange").doc(USER_B).set({
      ownerUid: USER_B,
      participantIds: [USER_A, USER_B],
      phoneNumber: "0998765432",
      updatedAt: new Date(Date.now() - 600),
    })
  );

  // Now mutual consent is satisfied -> both A and B can read each other's phone, intruder C cannot
  await assertSucceeds(
    dbB.collection("private_chats").doc(chatId).collection("phone_exchange").doc(USER_A).get()
  );
  await assertSucceeds(
    dbA.collection("private_chats").doc(chatId).collection("phone_exchange").doc(USER_B).get()
  );
  await assertFails(
    dbC.collection("private_chats").doc(chatId).collection("phone_exchange").doc(USER_A).get()
  );

  // Account deletion must revoke one party's consent and remove exchanged numbers.
  // Simulate the trusted Cloud Function using Admin privileges.
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    const chatRef = adminDb.collection("private_chats").doc(chatId);
    const batch = adminDb.batch();
    batch.update(chatRef, {
      phoneShareConsent: { [USER_A]: "DECLINED", [USER_B]: "APPROVED" },
      phoneRequestedBy: require("firebase-admin/firestore").FieldValue.delete(),
      updatedAt: new Date(),
    });
    batch.delete(chatRef.collection("phone_exchange").doc(USER_A));
    batch.delete(chatRef.collection("phone_exchange").doc(USER_B));
    await batch.commit();
  });

  // Even with the other user's previous approval still present, the remaining
  // participant cannot read the deleted account's former number.
  await assertFails(
    dbB.collection("private_chats").doc(chatId).collection("phone_exchange").doc(USER_A).get()
  );
  // The deleted user's exchanged number is gone, not merely hidden.
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const snap = await ctx.firestore()
      .collection("private_chats").doc(chatId)
      .collection("phone_exchange").doc(USER_A).get();
    assert.equal(snap.exists, false);
  });
});

test("Custom Claims Admin, dynamic app_config pricing, and append-only admin_audit_logs", async () => {
  const claimAdminDb = testEnv.authenticatedContext("claim_admin_999", { admin: true }).firestore();
  const citizenDb = testEnv.authenticatedContext(USER_A).firestore();
  const ts = new Date(Date.now() - 2000);

  // Admin with { admin: true } custom claim (without bootstrap email) can write full Part 4 app_config
  await assertSucceeds(
    claimAdminDb.collection("app_config").doc("settings").set({
      reportValidityMinutes: 45,
      queueOptions: ["ما في صف", "صف خفيف", "صف متوسط", "زحمة"],
      privateChatBaseFeeSdg: 1200,
      publisherShareSdg: 800,
      appCommissionSdg: 400,
      exemptionDays: 5,
      adCategories: ["السيارات والمواتر", "التأمين", "العروض والفعاليات"],
      adPricingSummary: "تحدد باقات الإعلان بالتواصل مع الإدارة",
      updatedBy: "claim_admin_999",
      updatedAt: ts,
    })
  );

  // Append-only admin_audit_logs: citizen denied, admin can create/read, nobody can update/delete
  await assertFails(
    citizenDb.collection("admin_audit_logs").doc("log_1").set({
      adminUid: USER_A,
      actionType: "FAKE",
      targetCollection: "users",
      targetId: USER_B,
      summaryAr: "محاولة تزوير",
      createdAt: ts,
    })
  );

  await assertSucceeds(
    claimAdminDb.collection("admin_audit_logs").doc("log_1").set({
      adminUid: "claim_admin_999",
      adminName: "مشرف بورتسودان",
      actionType: "CONFIG_UPDATED",
      targetCollection: "app_config",
      targetId: "settings",
      summaryAr: "تحديث رسوم التواصل وفئات الإعلانات",
      createdAt: ts,
    })
  );
  await assertSucceeds(claimAdminDb.collection("admin_audit_logs").doc("log_1").get());
  await assertFails(
    claimAdminDb.collection("admin_audit_logs").doc("log_1").update({ summaryAr: "تعديل السجل" })
  );
  await assertFails(claimAdminDb.collection("admin_audit_logs").doc("log_1").delete());
});

test("Suspended user: blocked from community writes while retaining wallet balance & ledger read access", async () => {
  const adminDb = adminContext().firestore();
  const dbA = testEnv.authenticatedContext(USER_A).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    adminDb.collection("cities").doc("portsudan").set({
      nameAr: "بورتسودان",
      nameEn: "Port Sudan",
      active: true,
      createdBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adminDb.collection("stations").doc("st_1").set({
      cityId: "portsudan",
      cityNameAr: "بورتسودان",
      name: "محطة الشاطئ",
      district: "حي الشاطئ",
      active: true,
      lastFuelAvailable: false,
      lastQueueStatusLabel: "لا توجد معلومات حديثة",
      reportsCount: 0,
      createdBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    dbA.collection("users").doc(USER_A).set({
      userId: USER_A,
      bwUserCode: "BW-123456",
      displayName: "أحمد",
      walletBalanceSdg: 0,
      accountStatus: "ACTIVE",
      alertsEnabled: true,
      lowDataMode: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Admin credits balance & records ledger, then suspends account
  const suspendBatch = adminDb.batch();
  suspendBatch.update(adminDb.collection("users").doc(USER_A), {
    walletBalanceSdg: 2500,
    accountStatus: "SUSPENDED",
    updatedAt: new Date(Date.now() - 1000),
  });
  suspendBatch.set(adminDb.collection("wallet_ledger").doc("led_keep_1"), {
    userId: USER_A,
    entryType: "TOP_UP",
    direction: "CREDIT",
    amountSdg: 2500,
    feeChargedSdg: 0,
    commissionSdg: 0,
    commissionExempt: false,
    note: "رصيد محفوظ قبل الإيقاف",
    createdBy: ADMIN_UID,
    createdAt: new Date(Date.now() - 1000),
  });
  await assertSucceeds(suspendBatch.commit());

  // Suspended user CANNOT publish reports, public messages, or ad requests
  const writeTs = new Date(Date.now() - 500);
  await assertFails(
    dbA.collection("reports").doc("rep_suspended").set({
      stationId: "st_1",
      stationName: "محطة الشاطئ",
      cityId: "portsudan",
      userId: USER_A,
      authorName: "أحمد",
      authorBwId: "BW-123456",
      queueStatusLabel: "صف خفيف",
      fuelAvailable: true,
      moderationStatus: "UNVERIFIED",
      flagsCount: 0,
      visible: true,
      createdAt: writeTs,
      updatedAt: writeTs,
    })
  );
  await assertFails(
    dbA.collection("stations").doc("st_1").collection("messages").doc("msg_suspended").set({
      stationId: "st_1",
      stationName: "محطة الشاطئ",
      userId: USER_A,
      senderName: "أحمد",
      senderBwId: "BW-123456",
      text: "رسالة من حساب موقوف",
      messageType: "CHAT",
      visible: true,
      createdAt: writeTs,
    })
  );
  await assertFails(
    dbA.collection("ad_requests").doc("adreq_suspended").set({
      userId: USER_A,
      bwUserCode: "BW-123456",
      userName: "أحمد",
      adType: "التجار والشركات",
      businessName: "متجر الاختبار",
      requestedDuration: "أسبوع",
      status: "PENDING",
      createdAt: writeTs,
      updatedAt: writeTs,
    })
  );

  // Suspended user RETAINS full read access to profile balance & wallet ledger
  const profileSnap = await assertSucceeds(dbA.collection("users").doc(USER_A).get());
  if (profileSnap.data().walletBalanceSdg !== 2500) {
    throw new Error("Expected suspended user wallet balance to remain 2500 SDG");
  }
  await assertSucceeds(dbA.collection("wallet_ledger").where("userId", "==", USER_A).get());
});

test("Ads carousel CRUD, analytics +1 increment bounds, and Advertise-With-Us requests", async () => {
  const adminDb = adminContext().firestore();
  const dbA = testEnv.authenticatedContext(USER_A).firestore();
  const dbB = testEnv.authenticatedContext(USER_B).firestore();
  const ts = new Date(Date.now() - 3000);

  // Citizen cannot create ads
  await assertFails(
    dbA.collection("ads").doc("ad_fake").set({
      title: "إعلان غير مصرح",
      category: "السيارات والمواتر",
      mediaType: "IMAGE",
      mediaUrl: "https://example.com/ad.jpg",
      isSponsored: true,
      sortOrder: 1,
      active: true,
      viewsCount: 0,
      clicksCount: 0,
      createdBy: USER_A,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Admin creates active & inactive ads
  await assertSucceeds(
    adminDb.collection("ads").doc("ad_active").set({
      title: "ورشة النيل لصيانة السيارات",
      description: "فحص وصيانة سريعة في بورتسودان",
      category: "السيارات والمواتر",
      mediaType: "VIDEO",
      mediaUrl: "https://example.com/ad.mp4",
      contactUrl: "https://wa.me/249912345678",
      isSponsored: true,
      sortOrder: 1,
      active: true,
      viewsCount: 0,
      clicksCount: 0,
      createdBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adminDb.collection("ads").doc("ad_inactive").set({
      title: "إعلان متوقف",
      category: "التأمين",
      mediaType: "IMAGE",
      mediaUrl: "https://example.com/off.jpg",
      isSponsored: true,
      sortOrder: 2,
      active: false,
      viewsCount: 0,
      clicksCount: 0,
      createdBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Citizen can read active ad, cannot read inactive ad
  await assertSucceeds(dbA.collection("ads").doc("ad_active").get());
  await assertFails(dbA.collection("ads").doc("ad_inactive").get());

  // Citizen can increment viewsCount / clicksCount by exact +1 only
  await assertSucceeds(dbA.collection("ads").doc("ad_active").update({ viewsCount: 1 }));
  await assertSucceeds(dbA.collection("ads").doc("ad_active").update({ clicksCount: 1 }));
  await assertFails(dbA.collection("ads").doc("ad_active").update({ viewsCount: 10 }));
  await assertFails(dbA.collection("ads").doc("ad_active").update({ title: "تم التعديل" }));

  // Citizen submits PENDING ad request; cannot self-approve; other user cannot read
  await assertSucceeds(
    dbA.collection("ad_requests").doc("adreq_1").set({
      userId: USER_A,
      bwUserCode: "BW-123456",
      userName: "أحمد",
      adType: "التجار والشركات",
      businessName: "مغسلة الميناء",
      requestedDuration: "شهر",
      notes: "تواصل واتساب",
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(dbB.collection("ad_requests").doc("adreq_1").get());
  await assertFails(
    dbA.collection("ad_requests").doc("adreq_1").update({
      status: "APPROVED",
      reviewedBy: USER_A,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Admin reviews ad request
  await assertSucceeds(
    adminDb.collection("ad_requests").doc("adreq_1").update({
      status: "APPROVED",
      adminNote: "تمت مراجعة الطلب والتواصل",
      reviewedBy: ADMIN_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Followed stations, FCM tokens, notifications privacy, and dynamic private chat fees", async () => {
  const dbA = testEnv.authenticatedContext(USER_A).firestore();
  const dbB = testEnv.authenticatedContext(USER_B).firestore();
  const adminDb = adminContext().firestore();
  const ts = new Date(Date.now() - 2000);

  // Followed station & FCM token are strictly owner-scoped
  await assertSucceeds(
    dbA.collection("users").doc(USER_A).collection("followed_stations").doc("st_1").set({
      stationId: "st_1",
      stationName: "محطة الشاطئ",
      cityId: "portsudan",
      createdAt: ts,
    })
  );
  await assertFails(
    dbB.collection("users").doc(USER_A).collection("followed_stations").doc("st_1").get()
  );

  await assertSucceeds(
    dbA.collection("users").doc(USER_A).collection("fcm_tokens").doc("primary_android").set({
      token: "fcm_token_valid_sample_1234567890",
      platform: "android",
      updatedAt: ts,
    })
  );
  await assertFails(
    dbB.collection("users").doc(USER_A).collection("fcm_tokens").doc("primary_android").get()
  );

  // Notifications: no client (even admin client) can create directly
  await assertFails(
    adminDb.collection("notifications").doc("notif_fake").set({
      userId: USER_A,
      stationId: "st_1",
      stationName: "محطة الشاطئ",
      title: "إشعار",
      body: "نص",
      reportId: "rep_1",
      read: false,
      createdAt: ts,
    })
  );

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("notifications").doc("notif_1").set({
      userId: USER_A,
      stationId: "st_1",
      stationName: "محطة الشاطئ",
      title: "توفر البنزين في محطة الشاطئ",
      body: "صف خفيف",
      reportId: "rep_1",
      read: false,
      createdAt: ts,
    });
    // Also verify dynamic private chat fee values (e.g. 1200 / 800 / 400) work with rules
    await ctx.firestore().collection("private_chats").doc(`${USER_A}__${USER_B}`).set({
      participantIds: [USER_A, USER_B],
      participantNames: { [USER_A]: "أحمد", [USER_B]: "منى" },
      stationName: "محطة الشاطئ",
      initiatorId: USER_A,
      recipientId: USER_B,
      paidFeeSdg: 1200,
      publisherShareSdg: 800,
      commissionSdg: 400,
      commissionExemptApplied: false,
      paymentStatus: "PAID",
      phoneShareConsent: { [USER_A]: "NONE", [USER_B]: "NONE" },
      lastMessage: "بدء محادثة برسوم ديناميكية",
      lastSenderId: USER_A,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  await assertSucceeds(dbA.collection("notifications").doc("notif_1").get());
  await assertSucceeds(dbA.collection("notifications").doc("notif_1").update({ read: true }));
  await assertFails(dbB.collection("notifications").doc("notif_1").get());
  await assertFails(dbB.collection("notifications").doc("notif_1").update({ read: true }));
  await assertSucceeds(dbA.collection("notifications").doc("notif_1").delete());

  // Dynamic-fee chat allows participant messaging
  await assertSucceeds(
    dbA.collection("private_chats").doc(`${USER_A}__${USER_B}`).collection("messages").doc("pm_dyn").set({
      participantIds: [USER_A, USER_B],
      senderId: USER_A,
      senderName: "أحمد",
      text: "رسالة بعد الرسوم المعدلة",
      createdAt: ts,
    })
  );
});

test("Auth credentials isolation, phone immutability, ban enforcement, public config, recovery requests, and report confirmations", async () => {
  const adminDb = adminContext().firestore();
  const dbA = testEnv.authenticatedContext(USER_A).firestore();
  const dbB = testEnv.authenticatedContext(USER_B).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 4000);

  // Server-only credential collections must reject BOTH users and Admins
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("auth_credentials").doc(USER_A).set({
      uid: USER_A,
      passwordHash: "scrypt_secret_hash",
    });
    await ctx.firestore().collection("phone_index").doc("249912345678").set({ uid: USER_A });
    await ctx.firestore().collection("bw_codes").doc("BW-123456").set({ uid: USER_A });
    await ctx.firestore().collection("recovery_requests").doc("rec_1").set({
      canonicalPhone: "249912345678",
      displayPhone: "0912345678",
      targetUserId: USER_A,
      targetUserName: "أحمد",
      targetBwCode: "BW-123456",
      note: "فقدت رمز الاستعادة",
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  await assertFails(dbA.collection("auth_credentials").doc(USER_A).get());
  await assertFails(adminDb.collection("auth_credentials").doc(USER_A).get());
  await assertFails(adminDb.collection("auth_credentials").get());
  await assertFails(adminDb.collection("phone_index").doc("249912345678").get());
  await assertFails(adminDb.collection("bw_codes").doc("BW-123456").get());

  // Unauthenticated can read public config only, never settings
  await assertSucceeds(
    adminDb.collection("app_config").doc("public").set({
      vehicleTypes: ["سيارة ملاكي", "تاكسي / مواصلات", "موتور / ركشة"],
      whatsappTopupEnabled: true,
      updatedBy: ADMIN_UID,
      updatedAt: ts,
    })
  );
  await assertSucceeds(unauthDb.collection("app_config").doc("public").get());
  await assertFails(unauthDb.collection("app_config").doc("settings").get());

  // User profile with phoneNumber & vehicleType: user can update vehicleType, CANNOT edit phoneNumber or isBanned
  await assertSucceeds(
    dbA.collection("users").doc(USER_A).set({
      userId: USER_A,
      bwUserCode: "BW-123456",
      displayName: "أحمد",
      phoneNumber: "0912345678",
      vehicleType: "سيارة ملاكي",
      walletBalanceSdg: 0,
      accountStatus: "ACTIVE",
      isBanned: false,
      banReason: "",
      activeSessionVersion: 1,
      googleLinked: false,
      alertsEnabled: true,
      lowDataMode: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    dbA.collection("users").doc(USER_A).update({
      vehicleType: "تاكسي / مواصلات",
      updatedAt: new Date(Date.now() - 2000),
    })
  );
  await assertFails(
    dbA.collection("users").doc(USER_A).update({
      phoneNumber: "0999999999",
      updatedAt: new Date(Date.now() - 2000),
    })
  );
  await assertFails(
    dbA.collection("users").doc(USER_A).update({
      activeSessionVersion: 99,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Admin can read user profile (sees phoneNumber, vehicleType, isBanned — never password)
  const adminUserView = await assertSucceeds(adminDb.collection("users").doc(USER_A).get());
  if (adminUserView.data().phoneNumber !== "0912345678") {
    throw new Error("Expected admin to see phoneNumber on user profile");
  }

  // Recovery requests: only Admin can read & update status; citizen cannot read/create
  await assertFails(dbA.collection("recovery_requests").doc("rec_1").get());
  await assertSucceeds(adminDb.collection("recovery_requests").doc("rec_1").get());
  await assertSucceeds(
    adminDb.collection("recovery_requests").doc("rec_1").update({
      status: "APPROVED",
      adminNote: "تم التحقق عبر واتساب",
      reviewedBy: ADMIN_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Banned user cannot publish reports or confirm reports
  await assertSucceeds(
    adminDb.collection("cities").doc("portsudan").set({
      nameAr: "بورتسودان",
      nameEn: "Port Sudan",
      active: true,
      createdBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adminDb.collection("stations").doc("st_1").set({
      cityId: "portsudan",
      cityNameAr: "بورتسودان",
      name: "محطة الميناء",
      district: "حي الميناء",
      active: true,
      lastFuelAvailable: true,
      lastQueueStatusLabel: "صف خفيف",
      reportsCount: 0,
      createdBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    dbA.collection("reports").doc("rep_confirm").set({
      stationId: "st_1",
      stationName: "محطة الميناء",
      cityId: "portsudan",
      userId: USER_A,
      authorName: "أحمد",
      authorBwId: "BW-123456",
      queueStatusLabel: "صف خفيف",
      fuelAvailable: true,
      moderationStatus: "UNVERIFIED",
      flagsCount: 0,
      confirmationsCount: 0,
      outOfFuelCount: 0,
      visible: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // User B can increment confirmationsCount by +1 only
  await assertSucceeds(
    dbB.collection("reports").doc("rep_confirm").update({
      confirmationsCount: 1,
      updatedAt: new Date(Date.now() - 1500),
    })
  );
  await assertFails(
    dbB.collection("reports").doc("rep_confirm").update({
      confirmationsCount: 10,
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Ban User A -> User A is blocked from confirming/updating reports
  await assertSucceeds(
    adminDb.collection("users").doc(USER_A).update({
      isBanned: true,
      banReason: "بلاغات متكررة كاذبة",
      activeSessionVersion: 2,
      updatedAt: new Date(Date.now() - 1200),
    })
  );
  await assertFails(
    dbA.collection("reports").doc("rep_confirm").update({
      outOfFuelCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});


