const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { onDocumentCreated, onDocumentUpdated } = require("firebase-functions/v2/firestore");
const { initializeApp } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore, FieldValue, Timestamp } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");
const {
  normalizeSudanesePhone,
  hashSecretScrypt,
  verifySecretScrypt,
  normalizeRecoveryCode,
  generateRecoveryCode,
  generateBwCode,
} = require("./authHelpers");
const {
  processQueryInPages,
  createDeletionAlias,
  buildPhoneShareRevocationPatch,
  buildDeletedReportPatch,
  buildDeletedLedgerPatch,
  buildDeletedReportFlagPatch,
} = require("./deletionHelpers");

initializeApp();

const DATABASE_ID = "ai-studio-android-539492bb-32a9-4305-bde6-38812ebc40cf";
const DEFAULT_BASE_CHAT_FEE_SDG = 1500;
const DEFAULT_PUBLISHER_SHARE_SDG = 1000;
const DEFAULT_EXEMPTION_DAYS = 7;
const DAY_MS = 24 * 60 * 60 * 1000;
const BOOTSTRAPPED_ADMIN_EMAIL = "msbfki115@gmail.com";
const MAX_FAILED_AUTH_ATTEMPTS = 5;
const LOCKOUT_MS = 15 * 60 * 1000;
const TEMP_RECOVERY_TTL_MS = 30 * 60 * 1000;

const db = getFirestore(DATABASE_ID);

async function loadAppPricing() {
  try {
    const snap = await db.collection("app_config").doc("settings").get();
    if (!snap.exists) {
      return {
        baseFeeSdg: DEFAULT_BASE_CHAT_FEE_SDG,
        publisherShareSdg: DEFAULT_PUBLISHER_SHARE_SDG,
        appCommissionSdg: DEFAULT_BASE_CHAT_FEE_SDG - DEFAULT_PUBLISHER_SHARE_SDG,
        exemptionDays: DEFAULT_EXEMPTION_DAYS,
      };
    }
    const d = snap.data() || {};
    const baseFeeSdg = Number.isFinite(d.privateChatBaseFeeSdg)
      ? Math.max(100, Number(d.privateChatBaseFeeSdg))
      : DEFAULT_BASE_CHAT_FEE_SDG;
    const publisherShareSdg = Number.isFinite(d.publisherShareSdg)
      ? Math.min(baseFeeSdg, Math.max(0, Number(d.publisherShareSdg)))
      : Math.min(baseFeeSdg, DEFAULT_PUBLISHER_SHARE_SDG);
    const appCommissionSdg = Math.max(0, baseFeeSdg - publisherShareSdg);
    const exemptionDays = Number.isFinite(d.exemptionDays)
      ? Math.max(0, Math.min(90, Number(d.exemptionDays)))
      : DEFAULT_EXEMPTION_DAYS;
    return { baseFeeSdg, publisherShareSdg, appCommissionSdg, exemptionDays };
  } catch (_) {
    return {
      baseFeeSdg: DEFAULT_BASE_CHAT_FEE_SDG,
      publisherShareSdg: DEFAULT_PUBLISHER_SHARE_SDG,
      appCommissionSdg: DEFAULT_BASE_CHAT_FEE_SDG - DEFAULT_PUBLISHER_SHARE_SDG,
      exemptionDays: DEFAULT_EXEMPTION_DAYS,
    };
  }
}

async function assertAdmin(auth) {
  if (!auth || !auth.uid) {
    throw new HttpsError("unauthenticated", "يجب تسجيل الدخول أولاً.");
  }
  if (auth.token && auth.token.admin === true) {
    return auth.uid;
  }
  const email = (auth.token && auth.token.email) || "";
  const emailVerified = Boolean(auth.token && auth.token.email_verified);
  if (emailVerified && email.toLowerCase() === BOOTSTRAPPED_ADMIN_EMAIL) {
    return auth.uid;
  }
  const adminDoc = await db.collection("admins").doc(auth.uid).get();
  if (!adminDoc.exists) {
    throw new HttpsError("permission-denied", "هذه العملية مخصصة للإدارة فقط.");
  }
  return auth.uid;
}

async function reserveUniqueBwCodeInTx(tx) {
  for (let i = 0; i < 8; i++) {
    const candidate = generateBwCode();
    const ref = db.collection("bw_codes").doc(candidate);
    const snap = await tx.get(ref);
    if (!snap.exists) {
      return { bwCode: candidate, bwRef: ref };
    }
  }
  throw new HttpsError("aborted", "تعذر توليد معرف BW فريد. حاول مرة أخرى.");
}

// --- Phone + Password Auth, Recovery, Ban & Account Deletion Cloud Functions ---

exports.registerWithPhone = onCall(
  { region: "us-central1", enforceAppCheck: true },
  async (request) => {
    const data = request.data || {};
    const displayName = typeof data.displayName === "string" ? data.displayName.trim() : "";
    const vehicleType = typeof data.vehicleType === "string" ? data.vehicleType.trim() : "";
    const password = typeof data.password === "string" ? data.password : "";
    const parsedPhone = normalizeSudanesePhone(typeof data.phone === "string" ? data.phone : "");

    if (displayName.length < 2 || displayName.length > 60) {
      throw new HttpsError("invalid-argument", "يرجى إدخال الاسم الكامل (من ٢ إلى ٦٠ حرفاً).");
    }
    if (!parsedPhone) {
      throw new HttpsError("invalid-argument", "يرجى إدخال رقم هاتف سوداني صحيح مثل 0912345678.");
    }
    if (vehicleType.length < 2 || vehicleType.length > 60) {
      throw new HttpsError("invalid-argument", "يرجى اختيار نوع المركبة.");
    }
    if (password.length < 6 || password.length > 128) {
      throw new HttpsError("invalid-argument", "كلمة المرور يجب أن تكون ٦ أحرف على الأقل.");
    }

    const phoneRef = db.collection("phone_index").doc(parsedPhone.canonical);
    const preCheck = await phoneRef.get();
    if (preCheck.exists) {
      throw new HttpsError(
        "already-exists",
        "رقم الهاتف مسجل مسبقاً. يمكنك تسجيل الدخول أو استعادة كلمة المرور."
      );
    }

    const userRecord = await getAuth().createUser({ displayName });
    const uid = userRecord.uid;
    const recoveryCode = generateRecoveryCode();
    const normalizedRecovery = normalizeRecoveryCode(recoveryCode);
    const passwordHash = hashSecretScrypt(password);
    const recoveryCodeHash = hashSecretScrypt(normalizedRecovery);

    try {
      const bwCode = await db.runTransaction(async (tx) => {
        const phoneSnap = await tx.get(phoneRef);
        if (phoneSnap.exists) {
          throw new HttpsError(
            "already-exists",
            "رقم الهاتف مسجل مسبقاً. يمكنك تسجيل الدخول أو استعادة كلمة المرور."
          );
        }
        const { bwCode: allocatedBw, bwRef } = await reserveUniqueBwCodeInTx(tx);

        tx.set(phoneRef, {
          uid,
          canonicalPhone: parsedPhone.canonical,
          createdAt: FieldValue.serverTimestamp(),
        });
        tx.set(bwRef, {
          uid,
          bwUserCode: allocatedBw,
          createdAt: FieldValue.serverTimestamp(),
        });
        tx.set(db.collection("auth_credentials").doc(uid), {
          uid,
          canonicalPhone: parsedPhone.canonical,
          passwordHash,
          recoveryCodeHash,
          tempRecoveryCodeHash: null,
          tempRecoveryExpiresAtMs: 0,
          failedAttempts: 0,
          lockedUntilMs: 0,
          sessionVersion: 1,
          updatedAt: FieldValue.serverTimestamp(),
        });

        const userRef = db.collection("users").doc(uid);
        tx.set(userRef, {
          userId: uid,
          bwUserCode: allocatedBw,
          displayName,
          phoneNumber: parsedPhone.display,
          vehicleType,
          walletBalanceSdg: 0,
          accountStatus: "ACTIVE",
          isBanned: false,
          banReason: "",
          activeSessionVersion: 1,
          googleLinked: false,
          alertsEnabled: true,
          lowDataMode: true,
          lastActiveAt: FieldValue.serverTimestamp(),
          createdAt: FieldValue.serverTimestamp(),
          updatedAt: FieldValue.serverTimestamp(),
        });
        tx.set(userRef.collection("private").doc("contact"), {
          userId: uid,
          phoneNumber: parsedPhone.display,
          updatedAt: FieldValue.serverTimestamp(),
        });
        tx.set(userRef.collection("activity").doc(), {
          userId: uid,
          actionType: "ACCOUNT_CREATED",
          title: "إنشاء الحساب بنجاح",
          detail: `${allocatedBw} • ${vehicleType}`,
          createdAt: FieldValue.serverTimestamp(),
        });

        return allocatedBw;
      });

      const customToken = await getAuth().createCustomToken(uid);
      return {
        customToken,
        uid,
        bwUserCode: bwCode,
        phoneNumber: parsedPhone.display,
        recoveryCode,
        sessionVersion: 1,
      };
    } catch (err) {
      await getAuth().deleteUser(uid).catch(() => {});
      throw err;
    }
  }
);

exports.loginWithPhone = onCall(
  { region: "us-central1", enforceAppCheck: true },
  async (request) => {
    const data = request.data || {};
    const password = typeof data.password === "string" ? data.password : "";
    const parsedPhone = normalizeSudanesePhone(typeof data.phone === "string" ? data.phone : "");

    if (!parsedPhone || password.length < 4) {
      throw new HttpsError("invalid-argument", "يرجى إدخال رقم الهاتف وكلمة المرور.");
    }

    const phoneSnap = await db.collection("phone_index").doc(parsedPhone.canonical).get();
    if (!phoneSnap.exists) {
      throw new HttpsError("unauthenticated", "رقم الهاتف أو كلمة المرور غير صحيحة.");
    }

    const uid = phoneSnap.data().uid;
    const credRef = db.collection("auth_credentials").doc(uid);
    const userRef = db.collection("users").doc(uid);
    const [credSnap, userSnap, adminSnap] = await Promise.all([
      credRef.get(),
      userRef.get(),
      db.collection("admins").doc(uid).get(),
    ]);

    if (!credSnap.exists || !userSnap.exists) {
      throw new HttpsError("unauthenticated", "بيانات الحساب غير متوفرة.");
    }

    const cred = credSnap.data() || {};
    const user = userSnap.data() || {};

    if (user.isBanned === true) {
      const reason = user.banReason ? `: ${user.banReason}` : "";
      throw new HttpsError("permission-denied", `تم حظر هذا الحساب${reason}. تواصل مع الإدارة.`);
    }

    const nowMs = Date.now();
    if ((cred.lockedUntilMs || 0) > nowMs) {
      const mins = Math.max(1, Math.ceil((cred.lockedUntilMs - nowMs) / 60000));
      throw new HttpsError(
        "resource-exhausted",
        `تم تقييد المحاولات مؤقتاً لحماية حسابك. حاول بعد ${mins} دقيقة.`
      );
    }

    if (!verifySecretScrypt(password, cred.passwordHash)) {
      const nextAttempts = Number(cred.failedAttempts || 0) + 1;
      const shouldLock = nextAttempts >= MAX_FAILED_AUTH_ATTEMPTS;
      await credRef.update({
        failedAttempts: shouldLock ? 0 : nextAttempts,
        lockedUntilMs: shouldLock ? nowMs + LOCKOUT_MS : 0,
        updatedAt: FieldValue.serverTimestamp(),
      });
      if (shouldLock) {
        throw new HttpsError(
          "resource-exhausted",
          "تجاوزت المحاولات المسموحة. تم تأمين الحساب لمدة ١٥ دقيقة."
        );
      }
      throw new HttpsError("unauthenticated", "رقم الهاتف أو كلمة المرور غير صحيحة.");
    }

    const sessionVersion = Number(user.activeSessionVersion || cred.sessionVersion || 1);
    await Promise.all([
      credRef.update({
        failedAttempts: 0,
        lockedUntilMs: 0,
        updatedAt: FieldValue.serverTimestamp(),
      }),
      userRef.update({
        lastActiveAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      }),
    ]);

    const claims = adminSnap.exists ? { admin: true } : undefined;
    const customToken = await getAuth().createCustomToken(uid, claims);
    return {
      customToken,
      uid,
      bwUserCode: user.bwUserCode || "",
      phoneNumber: user.phoneNumber || parsedPhone.display,
      sessionVersion,
    };
  }
);

exports.resetPasswordWithRecoveryCode = onCall(
  { region: "us-central1", enforceAppCheck: true },
  async (request) => {
    const data = request.data || {};
    const parsedPhone = normalizeSudanesePhone(typeof data.phone === "string" ? data.phone : "");
    const rawCode = normalizeRecoveryCode(typeof data.recoveryCode === "string" ? data.recoveryCode : "");
    const newPassword = typeof data.newPassword === "string" ? data.newPassword : "";

    if (!parsedPhone || rawCode.length < 6) {
      throw new HttpsError("invalid-argument", "يرجى إدخال رقم الهاتف ورمز الاستعادة.");
    }
    if (newPassword.length < 6 || newPassword.length > 128) {
      throw new HttpsError("invalid-argument", "كلمة المرور الجديدة يجب أن تكون ٦ أحرف على الأقل.");
    }

    const phoneSnap = await db.collection("phone_index").doc(parsedPhone.canonical).get();
    if (!phoneSnap.exists) {
      throw new HttpsError("permission-denied", "بيانات الاستعادة غير صحيحة.");
    }

    const uid = phoneSnap.data().uid;
    const credRef = db.collection("auth_credentials").doc(uid);
    const userRef = db.collection("users").doc(uid);
    const [credSnap, userSnap] = await Promise.all([credRef.get(), userRef.get()]);
    if (!credSnap.exists || !userSnap.exists) {
      throw new HttpsError("permission-denied", "بيانات الاستعادة غير صحيحة.");
    }

    const cred = credSnap.data() || {};
    const user = userSnap.data() || {};
    if (user.isBanned === true) {
      throw new HttpsError("permission-denied", "هذا الحساب محظور حالياً. تواصل مع الإدارة.");
    }

    const nowMs = Date.now();
    if ((cred.lockedUntilMs || 0) > nowMs) {
      const mins = Math.max(1, Math.ceil((cred.lockedUntilMs - nowMs) / 60000));
      throw new HttpsError("resource-exhausted", `يرجى الانتظار ${mins} دقيقة ثم إعادة المحاولة.`);
    }

    const matchesPermanent = verifySecretScrypt(rawCode, cred.recoveryCodeHash || "");
    const tempValid =
      Boolean(cred.tempRecoveryCodeHash) &&
      Number(cred.tempRecoveryExpiresAtMs || 0) > nowMs &&
      verifySecretScrypt(rawCode, cred.tempRecoveryCodeHash);

    if (!matchesPermanent && !tempValid) {
      const nextAttempts = Number(cred.failedAttempts || 0) + 1;
      const shouldLock = nextAttempts >= MAX_FAILED_AUTH_ATTEMPTS;
      await credRef.update({
        failedAttempts: shouldLock ? 0 : nextAttempts,
        lockedUntilMs: shouldLock ? nowMs + LOCKOUT_MS : 0,
        updatedAt: FieldValue.serverTimestamp(),
      });
      throw new HttpsError("permission-denied", "رمز الاستعادة غير صحيح أو منتهي الصلاحية.");
    }

    const nextRecoveryCode = generateRecoveryCode();
    const nextRecoveryHash = hashSecretScrypt(normalizeRecoveryCode(nextRecoveryCode));
    const nextPasswordHash = hashSecretScrypt(newPassword);
    const nextSessionVersion = Number(user.activeSessionVersion || cred.sessionVersion || 1) + 1;

    await db.runTransaction(async (tx) => {
      tx.update(credRef, {
        passwordHash: nextPasswordHash,
        recoveryCodeHash: nextRecoveryHash,
        tempRecoveryCodeHash: null,
        tempRecoveryExpiresAtMs: 0,
        failedAttempts: 0,
        lockedUntilMs: 0,
        sessionVersion: nextSessionVersion,
        updatedAt: FieldValue.serverTimestamp(),
      });
      tx.update(userRef, {
        activeSessionVersion: nextSessionVersion,
        lastActiveAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      });
      tx.set(userRef.collection("activity").doc(), {
        userId: uid,
        actionType: "PASSWORD_RESET",
        title: "استعادة وتغيير كلمة المرور",
        detail: "تمت إعادة تعيين كلمة المرور وتجديد رمز الاستعادة وإغلاق الجلسات السابقة",
        createdAt: FieldValue.serverTimestamp(),
      });
    });

    await getAuth().revokeRefreshTokens(uid).catch(() => {});
    const customToken = await getAuth().createCustomToken(uid);
    return {
      success: true,
      newRecoveryCode: nextRecoveryCode,
      customToken,
      sessionVersion: nextSessionVersion,
      uid,
    };
  }
);

exports.requestAdminRecovery = onCall(
  { region: "us-central1", enforceAppCheck: true },
  async (request) => {
    const data = request.data || {};
    const parsedPhone = normalizeSudanesePhone(typeof data.phone === "string" ? data.phone : "");
    const note = typeof data.note === "string" ? data.note.trim().slice(0, 240) : "";

    if (!parsedPhone) {
      throw new HttpsError("invalid-argument", "يرجى إدخال رقم الهاتف المسجل.");
    }

    const recentSnap = await db
      .collection("recovery_requests")
      .where("canonicalPhone", "==", parsedPhone.canonical)
      .where("status", "==", "PENDING")
      .limit(1)
      .get();
    if (!recentSnap.empty) {
      return {
        success: true,
        alreadyPending: true,
        message: "طلبك مسجل مسبقاً. يرجى إكمال التحقق مع الإدارة عبر واتساب 0964499266.",
      };
    }

    const phoneSnap = await db.collection("phone_index").doc(parsedPhone.canonical).get();
    let targetUserId = "";
    let targetUserName = "";
    let targetBwCode = "";
    if (phoneSnap.exists) {
      targetUserId = phoneSnap.data().uid;
      const uSnap = await db.collection("users").doc(targetUserId).get();
      if (uSnap.exists) {
        const u = uSnap.data() || {};
        targetUserName = u.displayName || "";
        targetBwCode = u.bwUserCode || "";
      }
    }

    await db.collection("recovery_requests").doc().set({
      canonicalPhone: parsedPhone.canonical,
      displayPhone: parsedPhone.display,
      targetUserId,
      targetUserName,
      targetBwCode,
      note,
      status: "PENDING",
      createdAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });

    return {
      success: true,
      alreadyPending: false,
      message: "تم تسجيل طلب الاستعادة. تواصل مع الإدارة عبر واتساب للتحقق وإصدار رمز مؤقت.",
    };
  }
);

exports.adminIssueTempRecoveryCode = onCall(
  { region: "us-central1", enforceAppCheck: true },
  async (request) => {
    const adminUid = await assertAdmin(request.auth);
    const data = request.data || {};
    const targetUserId = typeof data.targetUserId === "string" ? data.targetUserId.trim() : "";
    if (!targetUserId) {
      throw new HttpsError("invalid-argument", "يرجى تحديد المستخدم.");
    }

    const userRef = db.collection("users").doc(targetUserId);
    const credRef = db.collection("auth_credentials").doc(targetUserId);
    const [userSnap, credSnap] = await Promise.all([userRef.get(), credRef.get()]);
    if (!userSnap.exists) {
      throw new HttpsError("not-found", "حساب المستخدم غير موجود.");
    }
    const user = userSnap.data() || {};
    if (!user.phoneNumber) {
      throw new HttpsError("failed-precondition", "لا يوجد رقم هاتف مرتبط بهذا الحساب.");
    }

    const tempCode = `TMP-${generateRecoveryCode(2, 4)}`;
    const tempHash = hashSecretScrypt(normalizeRecoveryCode(tempCode));
    const expiresAtMs = Date.now() + TEMP_RECOVERY_TTL_MS;
    const parsedPhone = normalizeSudanesePhone(user.phoneNumber);

    if (credSnap.exists) {
      await credRef.update({
        tempRecoveryCodeHash: tempHash,
        tempRecoveryExpiresAtMs: expiresAtMs,
        updatedAt: FieldValue.serverTimestamp(),
      });
    } else {
      await credRef.set({
        uid: targetUserId,
        canonicalPhone: parsedPhone ? parsedPhone.canonical : "",
        passwordHash: "",
        recoveryCodeHash: "",
        tempRecoveryCodeHash: tempHash,
        tempRecoveryExpiresAtMs: expiresAtMs,
        failedAttempts: 0,
        lockedUntilMs: 0,
        sessionVersion: Number(user.activeSessionVersion || 1),
        updatedAt: FieldValue.serverTimestamp(),
      });
    }

    // Mark matching pending recovery requests as APPROVED
    const reqsSnap = await db
      .collection("recovery_requests")
      .where("targetUserId", "==", targetUserId)
      .where("status", "==", "PENDING")
      .limit(5)
      .get();
    if (!reqsSnap.empty) {
      const batch = db.batch();
      reqsSnap.forEach((doc) => {
        batch.update(doc.ref, {
          status: "APPROVED",
          reviewedBy: adminUid,
          adminNote: "تم إصدار رمز استعادة مؤقت للاستخدام لمرة واحدة",
          updatedAt: FieldValue.serverTimestamp(),
        });
      });
      await batch.commit();
    }

    await db.collection("admin_audit_logs").doc().set({
      adminUid,
      adminName: "مدير النظام",
      adminEmail: (request.auth.token && request.auth.token.email) || "",
      actionType: "TEMP_RECOVERY_CODE_ISSUED",
      targetCollection: "auth_credentials",
      targetId: targetUserId,
      summaryAr: `إصدار رمز استعادة مؤقت لمرة واحدة لـ ${user.displayName || user.bwUserCode}`,
      affectedData: "صالح لمدة ٣٠ دقيقة — لا تطلع الإدارة على كلمة المرور",
      createdAt: FieldValue.serverTimestamp(),
    });

    return {
      success: true,
      tempRecoveryCode: tempCode,
      expiresInMinutes: 30,
    };
  }
);

exports.changePassword = onCall(
  { region: "us-central1", enforceAppCheck: true },
  async (request) => {
    if (!request.auth || !request.auth.uid) {
      throw new HttpsError("unauthenticated", "يجب تسجيل الدخول أولاً.");
    }
    const uid = request.auth.uid;
    const data = request.data || {};
    const currentPassword = typeof data.currentPassword === "string" ? data.currentPassword : "";
    const newPassword = typeof data.newPassword === "string" ? data.newPassword : "";

    if (newPassword.length < 6 || newPassword.length > 128) {
      throw new HttpsError("invalid-argument", "كلمة المرور الجديدة يجب أن تكون ٦ أحرف على الأقل.");
    }

    const credRef = db.collection("auth_credentials").doc(uid);
    const userRef = db.collection("users").doc(uid);
    const [credSnap, userSnap] = await Promise.all([credRef.get(), userRef.get()]);
    if (!userSnap.exists) {
      throw new HttpsError("failed-precondition", "يرجى إكمال بيانات الحساب أولاً.");
    }
    const user = userSnap.data() || {};
    const cred = credSnap.exists ? credSnap.data() || {} : {};

    if (cred.passwordHash) {
      if (!verifySecretScrypt(currentPassword, cred.passwordHash)) {
        throw new HttpsError("permission-denied", "كلمة المرور الحالية غير صحيحة.");
      }
    }

    const nextPasswordHash = hashSecretScrypt(newPassword);
    const nextSessionVersion = Number(user.activeSessionVersion || cred.sessionVersion || 1) + 1;
    let recoveryCodeOut = null;

    if (!cred.recoveryCodeHash) {
      recoveryCodeOut = generateRecoveryCode();
    }

    const parsedPhone = normalizeSudanesePhone(user.phoneNumber || "");
    await db.runTransaction(async (tx) => {
      const credUpdate = {
        uid,
        canonicalPhone: cred.canonicalPhone || (parsedPhone ? parsedPhone.canonical : ""),
        passwordHash: nextPasswordHash,
        failedAttempts: 0,
        lockedUntilMs: 0,
        sessionVersion: nextSessionVersion,
        updatedAt: FieldValue.serverTimestamp(),
      };
      if (recoveryCodeOut) {
        credUpdate.recoveryCodeHash = hashSecretScrypt(normalizeRecoveryCode(recoveryCodeOut));
      }
      if (credSnap.exists) {
        tx.update(credRef, credUpdate);
      } else {
        tx.set(credRef, credUpdate);
      }
      tx.update(userRef, {
        activeSessionVersion: nextSessionVersion,
        updatedAt: FieldValue.serverTimestamp(),
      });
      tx.set(userRef.collection("activity").doc(), {
        userId: uid,
        actionType: "PASSWORD_CHANGED",
        title: "تغيير كلمة المرور",
        detail: "تم تحديث كلمة المرور وتأمين الجلسة النشطة",
        createdAt: FieldValue.serverTimestamp(),
      });
    });

    await getAuth().revokeRefreshTokens(uid).catch(() => {});
    const customToken = await getAuth().createCustomToken(uid);
    return {
      success: true,
      customToken,
      sessionVersion: nextSessionVersion,
      recoveryCode: recoveryCodeOut,
    };
  }
);

exports.rotateRecoveryCode = onCall(
  { region: "us-central1", enforceAppCheck: true },
  async (request) => {
    if (!request.auth || !request.auth.uid) {
      throw new HttpsError("unauthenticated", "يجب تسجيل الدخول أولاً.");
    }
    const uid = request.auth.uid;
    const data = request.data || {};
    const currentPassword = typeof data.currentPassword === "string" ? data.currentPassword : "";

    const credRef = db.collection("auth_credentials").doc(uid);
    const userRef = db.collection("users").doc(uid);
    const [credSnap, userSnap] = await Promise.all([credRef.get(), userRef.get()]);
    if (!userSnap.exists) {
      throw new HttpsError("failed-precondition", "الحساب غير مكتمل.");
    }
    const cred = credSnap.exists ? credSnap.data() || {} : {};
    const user = userSnap.data() || {};

    if (cred.passwordHash && !verifySecretScrypt(currentPassword, cred.passwordHash)) {
      throw new HttpsError("permission-denied", "كلمة المرور الحالية غير صحيحة.");
    }

    const newRecoveryCode = generateRecoveryCode();
    const newRecoveryHash = hashSecretScrypt(normalizeRecoveryCode(newRecoveryCode));
    const parsedPhone = normalizeSudanesePhone(user.phoneNumber || "");

    if (credSnap.exists) {
      await credRef.update({
        recoveryCodeHash: newRecoveryHash,
        tempRecoveryCodeHash: null,
        tempRecoveryExpiresAtMs: 0,
        updatedAt: FieldValue.serverTimestamp(),
      });
    } else {
      await credRef.set({
        uid,
        canonicalPhone: parsedPhone ? parsedPhone.canonical : "",
        passwordHash: "",
        recoveryCodeHash: newRecoveryHash,
        tempRecoveryCodeHash: null,
        tempRecoveryExpiresAtMs: 0,
        failedAttempts: 0,
        lockedUntilMs: 0,
        sessionVersion: Number(user.activeSessionVersion || 1),
        updatedAt: FieldValue.serverTimestamp(),
      });
    }

    await userRef.collection("activity").doc().set({
      userId: uid,
      actionType: "RECOVERY_CODE_ROTATED",
      title: "توليد رمز استعادة جديد",
      detail: "تم إلغاء الرمز السابق وإصدار رمز استعادة جديد",
      createdAt: FieldValue.serverTimestamp(),
    });

    return { success: true, recoveryCode: newRecoveryCode };
  }
);

exports.completeGoogleProfile = onCall(
  { region: "us-central1", enforceAppCheck: true },
  async (request) => {
    if (!request.auth || !request.auth.uid) {
      throw new HttpsError("unauthenticated", "يجب تسجيل الدخول أولاً.");
    }
    const uid = request.auth.uid;
    const data = request.data || {};
    const displayName = typeof data.displayName === "string" ? data.displayName.trim() : "";
    const vehicleType = typeof data.vehicleType === "string" ? data.vehicleType.trim() : "";
    const password = typeof data.password === "string" ? data.password : "";
    const parsedPhone = normalizeSudanesePhone(typeof data.phone === "string" ? data.phone : "");

    if (displayName.length < 2 || displayName.length > 60) {
      throw new HttpsError("invalid-argument", "يرجى إدخال الاسم الكامل.");
    }
    if (!parsedPhone) {
      throw new HttpsError("invalid-argument", "يرجى إدخال رقم هاتف سوداني صحيح.");
    }
    if (vehicleType.length < 2 || vehicleType.length > 60) {
      throw new HttpsError("invalid-argument", "يرجى اختيار نوع المركبة.");
    }
    if (password && (password.length < 6 || password.length > 128)) {
      throw new HttpsError("invalid-argument", "كلمة المرور يجب أن تكون ٦ أحرف على الأقل.");
    }

    const phoneRef = db.collection("phone_index").doc(parsedPhone.canonical);
    const userRef = db.collection("users").doc(uid);
    const credRef = db.collection("auth_credentials").doc(uid);
    const recoveryCode = password ? generateRecoveryCode() : null;

    const bwCode = await db.runTransaction(async (tx) => {
      const [phoneSnap, userSnap, credSnap] = await Promise.all([
        tx.get(phoneRef),
        tx.get(userRef),
        tx.get(credRef),
      ]);
      if (phoneSnap.exists && phoneSnap.data().uid !== uid) {
        throw new HttpsError("already-exists", "رقم الهاتف مستخدم في حساب آخر.");
      }

      const existingUser = userSnap.exists ? userSnap.data() || {} : {};
      if (existingUser.phoneNumber && existingUser.phoneNumber !== parsedPhone.display) {
        throw new HttpsError(
          "failed-precondition",
          "تم تسجيل رقم الهاتف مسبقاً ولا يمكن تغييره بدون تحقق."
        );
      }

      let allocatedBw = existingUser.bwUserCode;
      if (!allocatedBw || !/^BW-[0-9]{6}$/.test(allocatedBw)) {
        const res = await reserveUniqueBwCodeInTx(tx);
        allocatedBw = res.bwCode;
        tx.set(res.bwRef, {
          uid,
          bwUserCode: allocatedBw,
          createdAt: FieldValue.serverTimestamp(),
        });
      }

      tx.set(phoneRef, {
        uid,
        canonicalPhone: parsedPhone.canonical,
        createdAt: FieldValue.serverTimestamp(),
      });

      const baseUser = {
        userId: uid,
        bwUserCode: allocatedBw,
        displayName,
        phoneNumber: parsedPhone.display,
        vehicleType,
        googleLinked: true,
        activeSessionVersion: Number(existingUser.activeSessionVersion || 1),
        lastActiveAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      };
      if (userSnap.exists) {
        tx.update(userRef, baseUser);
      } else {
        tx.set(userRef, {
          ...baseUser,
          walletBalanceSdg: 0,
          accountStatus: "ACTIVE",
          isBanned: false,
          banReason: "",
          alertsEnabled: true,
          lowDataMode: true,
          createdAt: FieldValue.serverTimestamp(),
        });
      }

      tx.set(userRef.collection("private").doc("contact"), {
        userId: uid,
        phoneNumber: parsedPhone.display,
        updatedAt: FieldValue.serverTimestamp(),
      });

      if (password && recoveryCode) {
        const credPayload = {
          uid,
          canonicalPhone: parsedPhone.canonical,
          passwordHash: hashSecretScrypt(password),
          recoveryCodeHash: hashSecretScrypt(normalizeRecoveryCode(recoveryCode)),
          tempRecoveryCodeHash: null,
          tempRecoveryExpiresAtMs: 0,
          failedAttempts: 0,
          lockedUntilMs: 0,
          sessionVersion: Number(existingUser.activeSessionVersion || 1),
          updatedAt: FieldValue.serverTimestamp(),
        };
        if (credSnap.exists) tx.update(credRef, credPayload);
        else tx.set(credRef, credPayload);
      }
      return allocatedBw;
    });

    return {
      success: true,
      bwUserCode: bwCode,
      phoneNumber: parsedPhone.display,
      recoveryCode,
    };
  }
);

exports.adminSetUserBan = onCall(
  { region: "us-central1", enforceAppCheck: true },
  async (request) => {
    const adminUid = await assertAdmin(request.auth);
    const data = request.data || {};
    const targetUserId = typeof data.targetUserId === "string" ? data.targetUserId.trim() : "";
    const isBanned = Boolean(data.isBanned);
    const banReason = typeof data.banReason === "string" ? data.banReason.trim().slice(0, 200) : "";

    if (!targetUserId) {
      throw new HttpsError("invalid-argument", "يرجى تحديد المستخدم.");
    }
    if (targetUserId === adminUid && isBanned) {
      throw new HttpsError("failed-precondition", "لا يمكنك حظر حسابك الإداري.");
    }

    const userRef = db.collection("users").doc(targetUserId);
    const userSnap = await userRef.get();
    if (!userSnap.exists) {
      throw new HttpsError("not-found", "المستخدم غير موجود.");
    }
    const user = userSnap.data() || {};
    const nextVersion = Number(user.activeSessionVersion || 1) + (isBanned ? 1 : 0);

    await userRef.update({
      isBanned,
      banReason: isBanned ? banReason || "قرار إداري" : "",
      accountStatus: isBanned ? "SUSPENDED" : "ACTIVE",
      activeSessionVersion: nextVersion,
      updatedAt: FieldValue.serverTimestamp(),
    });

    if (isBanned) {
      await getAuth().revokeRefreshTokens(targetUserId).catch(() => {});
    }

    await db.collection("admin_audit_logs").doc().set({
      adminUid,
      adminName: "مدير النظام",
      adminEmail: (request.auth.token && request.auth.token.email) || "",
      actionType: isBanned ? "USER_BANNED" : "USER_UNBANNED",
      targetCollection: "users",
      targetId: targetUserId,
      summaryAr: isBanned
        ? `حظر حساب ${user.displayName || user.bwUserCode}`
        : `رفع الحظر عن ${user.displayName || user.bwUserCode}`,
      affectedData: banReason || "مع الاحتفاظ بالسجلات المالية",
      createdAt: FieldValue.serverTimestamp(),
    });

    return { success: true, isBanned, activeSessionVersion: nextVersion };
  }
);

exports.requestAccountDeletion = onCall(
  { region: "us-central1", enforceAppCheck: true },
  async (request) => {
    if (!request.auth || !request.auth.uid) {
      throw new HttpsError("unauthenticated", "يجب تسجيل الدخول أولاً.");
    }

    const uid = request.auth.uid;
    const data = request.data || {};
    const password = typeof data.password === "string" ? data.password : "";
    const confirmationText =
      typeof data.confirmationText === "string" ? data.confirmationText.trim() : "";

    if (confirmationText !== "حذف" && confirmationText.toUpperCase() !== "DELETE") {
      throw new HttpsError("invalid-argument", "يرجى كتابة كلمة «حذف» لتأكيد العملية.");
    }

    const credRef = db.collection("auth_credentials").doc(uid);
    const userRef = db.collection("users").doc(uid);
    const [credSnap, userSnap] = await Promise.all([credRef.get(), userRef.get()]);
    const credential = credSnap.exists ? credSnap.data() || {} : {};
    const user = userSnap.exists ? userSnap.data() || {} : {};

    // Phone/password accounts must prove the current password. Google-only
    // accounts must have authenticated recently. A missing profile is allowed
    // so a partially completed deletion can be retried safely.
    if (credential.passwordHash) {
      if (!verifySecretScrypt(password, credential.passwordHash)) {
        throw new HttpsError("permission-denied", "كلمة المرور الحالية غير صحيحة.");
      }
    } else if (userSnap.exists || credSnap.exists) {
      const authTimeMs = Number(request.auth.token && request.auth.token.auth_time || 0) * 1000;
      if (!authTimeMs || Date.now() - authTimeMs > 5 * 60 * 1000) {
        throw new HttpsError(
          "failed-precondition",
          "لأمان حسابك، سجّل الدخول من جديد ثم أعد طلب الحذف."
        );
      }
    }

    const deletionAlias = createDeletionAlias(uid);
    const parsedPhone = normalizeSudanesePhone(user.phoneNumber || "");
    const canonicalPhone =
      (parsedPhone && parsedPhone.canonical) ||
      (typeof credential.canonicalPhone === "string" &&
      /^249[0-9]{9}$/.test(credential.canonicalPhone)
        ? credential.canonicalPhone
        : "");

    // 1. Revoke consent and delete both exchanged numbers in every paid chat.
    const privateChatsQuery = db
      .collection("private_chats")
      .where("participantIds", "array-contains", uid);
    await processQueryInPages(privateChatsQuery, 100, async (chatDocs) => {
      for (const chatDoc of chatDocs) {
        const chatRef = chatDoc.ref;
        const patch = buildPhoneShareRevocationPatch(chatDoc.data() || {}, uid, deletionAlias);
        patch.phoneRequestedBy = FieldValue.delete();
        patch.updatedAt = FieldValue.serverTimestamp();

        const exchangeSnap = await chatRef.collection("phone_exchange").limit(10).get();
        const batch = db.batch();
        batch.update(chatRef, patch);
        exchangeSnap.docs.forEach((exchangeDoc) => batch.delete(exchangeDoc.ref));
        await batch.commit();

        // The remaining participant keeps their own messages and the paid-chat record.
        const messagesQuery = chatRef.collection("messages").where("senderId", "==", uid);
        await processQueryInPages(messagesQuery, 400, async (messageDocs) => {
          const messageBatch = db.batch();
          messageDocs.forEach((messageDoc) => messageBatch.delete(messageDoc.ref));
          await messageBatch.commit();
        });
      }
    });

    // Remove orphaned phone-exchange documents too.
    const phoneExchangeQuery = db
      .collectionGroup("phone_exchange")
      .where("ownerUid", "==", uid);
    await processQueryInPages(phoneExchangeQuery, 400, async (exchangeDocs) => {
      const batch = db.batch();
      exchangeDocs.forEach((doc) => batch.delete(doc.ref));
      await batch.commit();
    });

    // 2. Delete every page of the user's private subcollections.
    for (const sub of ["private", "followed_stations", "fcm_tokens", "activity"]) {
      await processQueryInPages(userRef.collection(sub), 400, async (subDocs) => {
        const batch = db.batch();
        subDocs.forEach((doc) => batch.delete(doc.ref));
        await batch.commit();
      });
    }

    // Remove the phone index only if it still belongs to this account.
    if (canonicalPhone) {
      const phoneIndexRef = db.collection("phone_index").doc(canonicalPhone);
      const phoneIndexSnap = await phoneIndexRef.get();
      if (phoneIndexSnap.exists && phoneIndexSnap.data().uid === uid) {
        await phoneIndexRef.delete();
      }
    }

    // Remove the unique BW-code lookup only if it still points to this account.
    const bwUserCode =
      typeof user.bwUserCode === "string" && /^BW-[0-9]{6}$/.test(user.bwUserCode)
        ? user.bwUserCode
        : "";
    if (bwUserCode) {
      const bwCodeRef = db.collection("bw_codes").doc(bwUserCode);
      const bwCodeSnap = await bwCodeRef.get();
      if (bwCodeSnap.exists && bwCodeSnap.data().uid === uid) {
        await bwCodeRef.delete();
      }
    }

    // Recovery requests may contain the raw phone number and account name.
    const recoveryQueries = [];
    if (canonicalPhone) {
      recoveryQueries.push(
        db.collection("recovery_requests").where("canonicalPhone", "==", canonicalPhone),
      );
    }
    recoveryQueries.push(
      db.collection("recovery_requests").where("targetUserId", "==", uid),
    );
    for (const recoveryQuery of recoveryQueries) {
      await processQueryInPages(recoveryQuery, 400, async (requestDocs) => {
        const batch = db.batch();
        requestDocs.forEach((doc) => batch.delete(doc.ref));
        await batch.commit();
      });
    }

    // 3. De-identify every public report while preserving station statistics.
    const reportsQuery = db.collection("reports").where("userId", "==", uid);
    await processQueryInPages(reportsQuery, 400, async (reportDocs) => {
      const batch = db.batch();
      reportDocs.forEach((doc) => {
        batch.update(doc.ref, {
          ...buildDeletedReportPatch(deletionAlias),
          updatedAt: FieldValue.serverTimestamp(),
        });
      });
      await batch.commit();

      // Notifications belong to their recipients, but must not keep quoting
      // the deleted author's name after the related report is anonymized.
      for (const reportDoc of reportDocs) {
        const reportNotifications = db
          .collection("notifications")
          .where("reportId", "==", reportDoc.id);
        await processQueryInPages(reportNotifications, 400, async (notificationDocs) => {
          const notificationBatch = db.batch();
          notificationDocs.forEach((notificationDoc) => {
            notificationBatch.update(notificationDoc.ref, {
              title: "تحديث بشأن محطة وقود",
              body: "تم تحديث تقرير المحطة. افتح التطبيق للاطلاع على أحدث المعلومات.",
            });
          });
          await notificationBatch.commit();
        });
      }
    });

    // Remove the deleted user's station messages and report-event messages.
    const stationMessagesQuery = db
      .collectionGroup("messages")
      .where("userId", "==", uid);
    await processQueryInPages(stationMessagesQuery, 400, async (messageDocs) => {
      const batch = db.batch();
      messageDocs.forEach((doc) => batch.delete(doc.ref));
      await batch.commit();
    });

    // Preserve financial amounts, but replace account identifiers and names.
    const ownedLedgerQuery = db.collection("wallet_ledger").where("userId", "==", uid);
    await processQueryInPages(ownedLedgerQuery, 400, async (ledgerDocs) => {
      const batch = db.batch();
      ledgerDocs.forEach((doc) => {
        batch.update(doc.ref, buildDeletedLedgerPatch(doc.data() || {}, uid, deletionAlias));
      });
      await batch.commit();
    });

    const relatedLedgerQuery = db
      .collection("wallet_ledger")
      .where("relatedUserId", "==", uid);
    await processQueryInPages(relatedLedgerQuery, 400, async (ledgerDocs) => {
      const batch = db.batch();
      ledgerDocs.forEach((doc) => {
        batch.update(doc.ref, buildDeletedLedgerPatch(doc.data() || {}, uid, deletionAlias));
      });
      await batch.commit();
    });

    // Remove pending top-ups; keep completed financial records anonymized.
    const topUpsQuery = db.collection("topup_requests").where("userId", "==", uid);
    await processQueryInPages(topUpsQuery, 400, async (topUpDocs) => {
      const batch = db.batch();
      topUpDocs.forEach((doc) => {
        const topUp = doc.data() || {};
        if (topUp.status === "PENDING") {
          batch.delete(doc.ref);
        } else {
          batch.update(doc.ref, {
            userId: deletionAlias,
            userName: "مستخدم محذوف",
            bwUserCode: FieldValue.delete(),
            whatsappNumber: FieldValue.delete(),
            phoneNumber: FieldValue.delete(),
            updatedAt: FieldValue.serverTimestamp(),
          });
        }
      });
      await batch.commit();
    });

    const reportFlagsQuery = db.collection("report_flags").where("reporterId", "==", uid);
    await processQueryInPages(reportFlagsQuery, 400, async (flagDocs) => {
      const batch = db.batch();
      flagDocs.forEach((doc) => {
        batch.update(doc.ref, {
          ...buildDeletedReportFlagPatch(deletionAlias),
          updatedAt: FieldValue.serverTimestamp(),
        });
      });
      await batch.commit();
    });

    const notificationsQuery = db.collection("notifications").where("userId", "==", uid);
    await processQueryInPages(notificationsQuery, 400, async (notificationDocs) => {
      const batch = db.batch();
      notificationDocs.forEach((doc) => batch.delete(doc.ref));
      await batch.commit();
    });

    // 4. Keep only a pseudonymous deletion audit record; remove credentials/profile.
    await db.collection("account_deletion_logs").doc(deletionAlias).set({
      deletedUidHash: deletionAlias,
      walletBalanceAtDeletionSdg: Number(user.walletBalanceSdg || 0),
      financialRecordsPreserved: true,
      deletedAt: FieldValue.serverTimestamp(),
    });

    const adminAuditQuery = db.collection("admin_audit_logs").where("adminUid", "==", uid);
    await processQueryInPages(adminAuditQuery, 400, async (auditDocs) => {
      const batch = db.batch();
      auditDocs.forEach((doc) => {
        batch.update(doc.ref, {
          adminUid: deletionAlias,
          adminName: "مستخدم محذوف",
          adminEmail: FieldValue.delete(),
        });
      });
      await batch.commit();
    });

    if (credSnap.exists) await credRef.delete();
    if (userSnap.exists) await userRef.delete();
    await db.collection("admins").doc(uid).delete().catch(() => {});

    await getAuth().deleteUser(uid).catch((error) => {
      if (error && error.code !== "auth/user-not-found") throw error;
    });

    return { success: true };
  }
);

async function dispatchFollowerNotifications(report, reportId) {
  const stationId = report.stationId;
  const stationName = report.stationName || "طرمبة";
  const queueLabel = report.queueStatusLabel || "";
  if (!stationId) return;

  const isAvailable = report.fuelAvailable !== false;
  const title = isAvailable
    ? `توفر البنزين في ${stationName}`
    : `تنبيه: انتهى البنزين في ${stationName}`;
  const body = `أبلغ ${report.authorName || "مواطن"} الآن • ${queueLabel}`;

  try {
    await getMessaging().send({
      topic: `station_${stationId}`,
      notification: { title, body },
      data: { stationId, reportId, type: "FUEL_REPORT" },
      android: {
        notification: { channelId: "fuel_alerts" },
      },
    });
  } catch (err) {
    console.warn("Topic notification skipped:", err && err.message);
  }

  const followersSnap = await db
    .collectionGroup("followed_stations")
    .where("stationId", "==", stationId)
    .limit(500)
    .get();

  if (followersSnap.empty) return;

  const tokens = [];
  const notifBatch = db.batch();
  let writes = 0;

  for (const followerDoc of followersSnap.docs) {
    const userDocRef = followerDoc.ref.parent.parent;
    if (!userDocRef) continue;
    const followerUid = userDocRef.id;
    if (followerUid === report.userId) continue;

    const userSnap = await userDocRef.get();
    if (!userSnap.exists) continue;
    const uData = userSnap.data() || {};
    if (
      uData.alertsEnabled === false ||
      uData.accountStatus === "SUSPENDED" ||
      uData.isBanned === true
    ) {
      continue;
    }

    const notifRef = db.collection("notifications").doc();
    notifBatch.set(notifRef, {
      userId: followerUid,
      stationId,
      stationName,
      title,
      body,
      reportId,
      read: false,
      createdAt: FieldValue.serverTimestamp(),
    });
    writes++;

    const tokenSnap = await userDocRef.collection("fcm_tokens").limit(5).get();
    tokenSnap.forEach((tDoc) => {
      const tokenVal = tDoc.data() && tDoc.data().token;
      if (tokenVal) tokens.push(tokenVal);
    });
  }

  if (writes > 0) {
    await notifBatch.commit();
  }

  if (tokens.length > 0) {
    const uniqueTokens = Array.from(new Set(tokens)).slice(0, 500);
    try {
      await getMessaging().sendEachForMulticast({
        tokens: uniqueTokens,
        notification: { title, body },
        data: { stationId, reportId, type: "FUEL_REPORT" },
        android: {
          notification: { channelId: "fuel_alerts" },
        },
      });
    } catch (err) {
      console.warn("Multicast FCM failed:", err && err.message);
    }
  }
}

exports.onReportCreated = onDocumentCreated(
  {
    document: "reports/{reportId}",
    database: DATABASE_ID,
    region: "us-central1",
  },
  async (event) => {
    const snap = event.data;
    if (!snap) return;
    const report = snap.data();
    const reportId = event.params.reportId;

    // New citizen reports start as UNVERIFIED. Do not grant the 7-day
    // commission exemption until an administrator verifies the report;
    // onReportUpdated handles that transition.
    if (!report || !report.userId || report.visible === false) return;
    if (["REJECTED", "HIDDEN", "FLAGGED"].includes(report.moderationStatus)) return;

    await dispatchFollowerNotifications(report, reportId);
  }
);
exports.onReportUpdated = onDocumentUpdated(
  {
    document: "reports/{reportId}",
    database: DATABASE_ID,
    region: "us-central1",
  },
  async (event) => {
    const afterSnap = event.data && event.data.after;
    const beforeSnap = event.data && event.data.before;
    if (!afterSnap || !beforeSnap) return;

    const before = beforeSnap.data() || {};
    const after = afterSnap.data() || {};
    const reportId = event.params.reportId;
    if (!after.userId) return;

    const statusChanged =
      before.moderationStatus !== after.moderationStatus || before.visible !== after.visible;
    if (!statusChanged) return;

    const pricing = await loadAppPricing();
    const exemptionMs = pricing.exemptionDays * DAY_MS;

    const isBadReport =
      after.visible === false || ["REJECTED", "HIDDEN", "FLAGGED"].includes(after.moderationStatus);

    const userRef = db.collection("users").doc(after.userId);

    if (isBadReport) {
      const recentValidSnap = await db
        .collection("reports")
        .where("userId", "==", after.userId)
        .where("visible", "==", true)
        .limit(10)
        .get();

      let fallbackExemptMs = 0;
      let fallbackReportId = null;
      recentValidSnap.forEach((doc) => {
        if (doc.id === reportId) return;
        const d = doc.data();
        if (!["REJECTED", "HIDDEN", "FLAGGED"].includes(d.moderationStatus) && d.createdAt) {
          const candidateMs = d.createdAt.toMillis() + exemptionMs;
          if (candidateMs > fallbackExemptMs) {
            fallbackExemptMs = candidateMs;
            fallbackReportId = doc.id;
          }
        }
      });

      await db.runTransaction(async (tx) => {
        const userSnap = await tx.get(userRef);
        if (!userSnap.exists) return;
        const userData = userSnap.data() || {};
        if (userData.lastValidReportId !== reportId) return;

        if (fallbackExemptMs > Date.now() && fallbackReportId) {
          tx.update(userRef, {
            commissionExemptUntil: Timestamp.fromMillis(fallbackExemptMs),
            lastValidReportId: fallbackReportId,
            updatedAt: FieldValue.serverTimestamp(),
          });
        } else {
          tx.update(userRef, {
            commissionExemptUntil: FieldValue.delete(),
            lastValidReportId: FieldValue.delete(),
            updatedAt: FieldValue.serverTimestamp(),
          });
        }
      });
    } else if (after.moderationStatus === "VERIFIED" && after.visible === true && exemptionMs > 0) {
      const reportMs = after.createdAt ? after.createdAt.toMillis() : Date.now();
      const exemptMs = reportMs + exemptionMs;
      if (exemptMs > Date.now()) {
        await userRef.update({
          commissionExemptUntil: Timestamp.fromMillis(exemptMs),
          lastValidReportId: reportId,
          updatedAt: FieldValue.serverTimestamp(),
        });
      }
    }
  }
);

exports.unlockPrivateChat = onCall(
  {
    region: "us-central1",
    enforceAppCheck: true,
  },
  async (request) => {
    if (!request.auth || !request.auth.uid) {
      throw new HttpsError("unauthenticated", "يجب تسجيل الدخول أولاً.");
    }

    const callerUid = request.auth.uid;
    const data = request.data || {};
    const recipientId = typeof data.recipientId === "string" ? data.recipientId.trim() : "";
    const recipientName =
      typeof data.recipientName === "string" ? data.recipientName.trim().slice(0, 60) : "مواطن";
    const stationName =
      typeof data.stationName === "string" ? data.stationName.trim().slice(0, 80) : "";
    const reportId = typeof data.reportId === "string" ? data.reportId.trim().slice(0, 128) : "";
    const idempotencyKey =
      typeof data.idempotencyKey === "string"
        ? data.idempotencyKey.trim().replace(/[^a-zA-Z0-9_-]/g, "").slice(0, 96)
        : "";

    if (!recipientId || recipientId === callerUid) {
      throw new HttpsError("invalid-argument", "لا يمكن بدء محادثة خاصة مع هذا الحساب.");
    }

    const pricing = await loadAppPricing();
    const participants = [callerUid, recipientId].sort();
    const chatId = `${participants[0]}__${participants[1]}`;
    const chatRef = db.collection("private_chats").doc(chatId);
    const callerRef = db.collection("users").doc(callerUid);
    const recipientRef = db.collection("users").doc(recipientId);
    const idempRef = idempotencyKey
      ? db.collection("wallet_idempotency").doc(`${callerUid}_${idempotencyKey}`)
      : null;

    return await db.runTransaction(async (tx) => {
      if (idempRef) {
        const idempSnap = await tx.get(idempRef);
        if (idempSnap.exists) {
          return idempSnap.data();
        }
      }

      const existingChat = await tx.get(chatRef);
      if (existingChat.exists && (existingChat.data() || {}).paymentStatus === "PAID") {
        const res = {
          success: true,
          alreadyUnlocked: true,
          chatId,
          paidFeeSdg: 0,
          commissionSdg: 0,
          commissionExemptApplied: false,
        };
        if (idempRef) tx.set(idempRef, res);
        return res;
      }

      const [callerSnap, recipientSnap] = await Promise.all([
        tx.get(callerRef),
        tx.get(recipientRef),
      ]);
      if (!callerSnap.exists) {
        throw new HttpsError("failed-precondition", "ملف حسابك غير مكتمل.");
      }
      if (!recipientSnap.exists) {
        throw new HttpsError("not-found", "حساب ناشر التقرير غير موجود.");
      }

      const caller = callerSnap.data() || {};
      const recipient = recipientSnap.data() || {};

      if (caller.accountStatus === "SUSPENDED" || caller.isBanned === true) {
        throw new HttpsError("permission-denied", "تم إيقاف هذا الحساب من تنفيذ العمليات المالية.");
      }
      if (recipient.isBanned === true) {
        throw new HttpsError("failed-precondition", "لا يمكن التواصل مع هذا الحساب حالياً.");
      }

      const serverNowMs = Date.now();
      const isExempt = Boolean(
        caller.commissionExemptUntil && caller.commissionExemptUntil.toMillis() > serverNowMs
      );
      const totalFee = isExempt ? pricing.publisherShareSdg : pricing.baseFeeSdg;
      const commission = isExempt ? 0 : pricing.appCommissionSdg;
      const currentBalance = Number(caller.walletBalanceSdg || 0);

      if (currentBalance < totalFee) {
        throw new HttpsError(
          "failed-precondition",
          `رصيد المحفظة غير كافٍ. المطلوب ${totalFee} ج.س ورصيدك الحالي ${currentBalance} ج.س.`
        );
      }

      const callerDisplayName = (caller.displayName || "مواطن").slice(0, 60);
      const recipientDisplayName = (recipient.displayName || recipientName || "مواطن").slice(0, 60);

      tx.update(callerRef, {
        walletBalanceSdg: currentBalance - totalFee,
        updatedAt: FieldValue.serverTimestamp(),
      });

      tx.update(recipientRef, {
        walletBalanceSdg: FieldValue.increment(pricing.publisherShareSdg),
        updatedAt: FieldValue.serverTimestamp(),
      });

      const chatPayload = {
        participantIds: participants,
        participantNames: {
          [callerUid]: callerDisplayName,
          [recipientId]: recipientDisplayName,
        },
        stationName,
        initiatorId: callerUid,
        recipientId,
        paidFeeSdg: totalFee,
        publisherShareSdg: pricing.publisherShareSdg,
        commissionSdg: commission,
        commissionExemptApplied: isExempt,
        paymentStatus: "PAID",
        phoneShareConsent: {
          [callerUid]: "NONE",
          [recipientId]: "NONE",
        },
        lastMessage: "تم دفع رسوم التواصل الخاص وتفعيل المحادثة",
        lastSenderId: callerUid,
        createdAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      };
      if (reportId) {
        chatPayload.reportId = reportId;
      }
      tx.set(chatRef, chatPayload);

      const buyerLedgerRef = db.collection("wallet_ledger").doc();
      tx.set(buyerLedgerRef, {
        userId: callerUid,
        relatedUserId: recipientId,
        relatedUserName: recipientDisplayName,
        chatId,
        entryType: "CHAT_PAYMENT",
        direction: "DEBIT",
        amountSdg: totalFee,
        feeChargedSdg: totalFee,
        commissionSdg: commission,
        commissionExempt: isExempt,
        note: isExempt
          ? `تواصل خاص مع ${recipientDisplayName} (معفى من العمولة)`
          : `تواصل خاص مع ${recipientDisplayName} (يشمل ${commission} ج.س عمولة)`,
        createdBy: callerUid,
        createdAt: FieldValue.serverTimestamp(),
      });

      const sellerLedgerRef = db.collection("wallet_ledger").doc();
      tx.set(sellerLedgerRef, {
        userId: recipientId,
        relatedUserId: callerUid,
        relatedUserName: callerDisplayName,
        chatId,
        entryType: "PUBLISHER_EARNING",
        direction: "CREDIT",
        amountSdg: pricing.publisherShareSdg,
        feeChargedSdg: totalFee,
        commissionSdg: commission,
        commissionExempt: isExempt,
        note: `مستحق تواصل خاص من ${callerDisplayName}`,
        createdBy: callerUid,
        createdAt: FieldValue.serverTimestamp(),
      });

      if (commission > 0) {
        const commLedgerRef = db.collection("wallet_ledger").doc();
        tx.set(commLedgerRef, {
          userId: callerUid,
          relatedUserId: recipientId,
          relatedUserName: recipientDisplayName,
          chatId,
          entryType: "APP_COMMISSION",
          direction: "INFO",
          amountSdg: commission,
          feeChargedSdg: totalFee,
          commissionSdg: commission,
          commissionExempt: false,
          note: "عمولة التطبيق على التواصل الخاص",
          createdBy: callerUid,
          createdAt: FieldValue.serverTimestamp(),
        });
      }

      tx.set(callerRef.collection("activity").doc(), {
        userId: callerUid,
        actionType: "PRIVATE_CHAT_UNLOCKED",
        title: "تفعيل تواصل خاص",
        detail: `${recipientDisplayName} • ${totalFee} ج.س`,
        createdAt: FieldValue.serverTimestamp(),
      });

      const result = {
        success: true,
        alreadyUnlocked: false,
        chatId,
        paidFeeSdg: totalFee,
        commissionSdg: commission,
        commissionExemptApplied: isExempt,
      };
      if (idempRef) tx.set(idempRef, result);
      return result;
    });
  }
);

exports.adminCreditWallet = onCall(
  {
    region: "us-central1",
    enforceAppCheck: true,
  },
  async (request) => {
    const adminUid = await assertAdmin(request.auth);
    const data = request.data || {};
    const targetUserId = typeof data.targetUserId === "string" ? data.targetUserId.trim() : "";
    const topupRequestId =
      typeof data.topupRequestId === "string" ? data.topupRequestId.trim() : "";
    const amountSdg = Math.floor(Number(data.amountSdg || 0));
    const adminNote =
      typeof data.adminNote === "string" ? data.adminNote.trim().slice(0, 200) : "شحن عبر واتساب";

    if (!targetUserId || amountSdg < 100 || amountSdg > 1000000) {
      throw new HttpsError("invalid-argument", "يرجى تحديد المستخدم ومبلغ الشحن الصحيح.");
    }

    const userRef = db.collection("users").doc(targetUserId);
    const ledgerRef = db.collection("wallet_ledger").doc();
    const topupRef = topupRequestId ? db.collection("topup_requests").doc(topupRequestId) : null;

    await db.runTransaction(async (tx) => {
      const userSnap = await tx.get(userRef);
      if (!userSnap.exists) {
        throw new HttpsError("not-found", "حساب المستخدم غير موجود.");
      }
      if (topupRef) {
        const reqSnap = await tx.get(topupRef);
        if (!reqSnap.exists) {
          throw new HttpsError("not-found", "طلب الشحن غير موجود.");
        }
        if ((reqSnap.data() || {}).status !== "PENDING") {
          throw new HttpsError("failed-precondition", "تمت معالجة هذا الطلب مسبقاً.");
        }
        tx.update(topupRef, {
          status: "APPROVED",
          approvedAmountSdg: amountSdg,
          adminNote,
          reviewedBy: adminUid,
          updatedAt: FieldValue.serverTimestamp(),
        });
      }

      tx.update(userRef, {
        walletBalanceSdg: FieldValue.increment(amountSdg),
        updatedAt: FieldValue.serverTimestamp(),
      });

      const ledgerPayload = {
        userId: targetUserId,
        entryType: "TOP_UP",
        direction: "CREDIT",
        amountSdg,
        feeChargedSdg: 0,
        commissionSdg: 0,
        commissionExempt: false,
        note: adminNote || "شحن رصيد المحفظة من الإدارة",
        createdBy: adminUid,
        createdAt: FieldValue.serverTimestamp(),
      };
      if (topupRequestId) {
        ledgerPayload.topupRequestId = topupRequestId;
      }
      tx.set(ledgerRef, ledgerPayload);

      tx.set(userRef.collection("activity").doc(), {
        userId: targetUserId,
        actionType: "WALLET_TOPUP",
        title: "شحن رصيد المحفظة",
        detail: `تمت إضافة ${amountSdg} ج.س بعد مراجعة الإدارة`,
        createdAt: FieldValue.serverTimestamp(),
      });
    });

    return { success: true, amountSdg };
  }
);

exports.setAdminClaim = onCall(
  {
    region: "us-central1",
    enforceAppCheck: true,
  },
  async (request) => {
    const adminUid = await assertAdmin(request.auth);
    const data = request.data || {};
    const targetUserId = typeof data.targetUserId === "string" ? data.targetUserId.trim() : "";
    const grantAdmin = Boolean(data.grantAdmin);

    if (!targetUserId) {
      throw new HttpsError("invalid-argument", "يرجى تحديد المستخدم.");
    }
    if (targetUserId === adminUid && !grantAdmin) {
      throw new HttpsError("failed-precondition", "لا يمكنك سحب صلاحية الإدارة من نفسك.");
    }

    const userRecord = await getAuth().getUser(targetUserId);
    const existingClaims = userRecord.customClaims || {};
    await getAuth().setCustomUserClaims(targetUserId, {
      ...existingClaims,
      admin: grantAdmin,
    });

    const adminRef = db.collection("admins").doc(targetUserId);
    if (grantAdmin) {
      await adminRef.set({
        grantedBy: adminUid,
        updatedAt: FieldValue.serverTimestamp(),
      });
    } else {
      await adminRef.delete();
    }

    await db.collection("admin_audit_logs").doc().set({
      adminUid,
      adminName: "مدير النظام",
      adminEmail: (request.auth.token && request.auth.token.email) || "",
      actionType: grantAdmin ? "ADMIN_CLAIM_GRANTED" : "ADMIN_CLAIM_REVOKED",
      targetCollection: "admins",
      targetId: targetUserId,
      summaryAr: grantAdmin
        ? `منح صلاحية الإدارة لـ ${userRecord.displayName || targetUserId}`
        : `سحب صلاحية الإدارة من ${userRecord.displayName || targetUserId}`,
      affectedData: "",
      createdAt: FieldValue.serverTimestamp(),
    });

    return { success: true, targetUserId, admin: grantAdmin };
  }
);
