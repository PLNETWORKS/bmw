const { test, describe, before, after, beforeEach } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require('@firebase/rules-unit-testing');

const PROJECT_ID = 'demo-no-project';
const RULES = fs.readFileSync('firestore.rules', 'utf8');

const SUPER_UID = 'uid-super-1';
const SUPER_EMAIL = 'superadmin@laprimera.do';
const SUP_UID = 'uid-supervisor-1';
const SUP_EMAIL = 'supervisor@laprimera.do';
const OP_UID = 'uid-operador-1';
const OP_EMAIL = 'operador@laprimera.do';
const INACTIVE_UID = 'uid-inactive-1';
const INACTIVE_EMAIL = 'inactivo@laprimera.do';
const OUTSIDER_UID = 'uid-outsider-1';
const OUTSIDER_EMAIL = 'externo@gmail.com';

const pastDate = () => new Date(Date.now() - 5000);
const futureDate = () => new Date(Date.now() + 3600_000);

function validLotteryPayload(numericId = 101) {
  return {
    numericId,
    name: 'La Primera Mediodía',
    initials: 'LP 12PM',
    consortium: 'La Primera (RD)',
    category: 'PRINCIPAL',
    operatingDaysLabel: 'Todos los días · 12:00 PM',
    activeDays: [1, 2, 3, 4, 5, 6, 7],
    closeHour: 12,
    closeMinute: 0,
    leadAlertMinutes: 2,
    precierreMinutes: 5.0,
    enabled: true,
    soundPolicyOverride: 'GLOBAL',
    escalationOverrideSeconds: 0,
    daySchedules: [
      { dayOfWeek: 1, closeHour: 12, closeMinute: 0, leadAlertMinutes: 2, precierreMinutes: 5.0 },
    ],
    updatedByEmail: SUPER_EMAIL,
    createdAt: pastDate(),
    updatedAt: pastDate(),
  };
}

function validAuditPayload(userId = OP_UID) {
  return {
    userId,
    blockKey: '2_12:00',
    alertTimeLabel: '11:58 AM',
    closeTimeLabel: '12:00 PM',
    lotteriesSummary: 'La Primera Mediodía (LP 12PM)',
    lotteryCount: 1,
    triggeredAtMillis: Date.now() - 10_000,
    confirmedAtMillis: 0,
    responseSeconds: -1,
    confirmedByEmail: '',
    confirmedByRole: '',
    whatsappMode: 'ACCESSIBILITY',
    whatsappStatus: 'PENDIENTE',
    whatsappDetail: '',
    targetContact: '+18095550101',
    escalation: false,
    simulation: false,
    soundEnabled: true,
    lightingMode: 'MAX_SCREEN_LED_STROBE',
    vibrationEnabled: true,
    policyMatched: 'ALWAYS_SOUND',
    createdAt: pastDate(),
    updatedAt: pastDate(),
  };
}

let testEnv;

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules: RULES,
      host: '127.0.0.1',
      port: 8085,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

function ctxFor(uid, email, emailVerified = true) {
  return testEnv
    .authenticatedContext(uid, { email, email_verified: emailVerified })
    .firestore();
}

async function seedStandardUsers() {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const now = pastDate();
    await db.collection('system_config').doc('bootstrap').set({
      superuserEmail: SUPER_EMAIL,
      superuserUid: SUPER_UID,
      claimedAt: now,
    });
    await db.collection('authorized_users').doc(SUPER_EMAIL).set({
      email: SUPER_EMAIL,
      fullName: 'Superusuario Único',
      whatsappPhone: '+18095550001',
      role: 'SUPERUSER',
      active: true,
      createdByEmail: SUPER_EMAIL,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection('authorized_users').doc(SUP_EMAIL).set({
      email: SUP_EMAIL,
      fullName: 'Supervisor Turno',
      whatsappPhone: '+18095550002',
      role: 'SUPERVISOR',
      active: true,
      createdByEmail: SUPER_EMAIL,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection('authorized_users').doc(OP_EMAIL).set({
      email: OP_EMAIL,
      fullName: 'Operador Premiación',
      whatsappPhone: '+18095550003',
      role: 'OPERADOR',
      active: true,
      createdByEmail: SUPER_EMAIL,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection('authorized_users').doc(INACTIVE_EMAIL).set({
      email: INACTIVE_EMAIL,
      fullName: 'Usuario Desactivado',
      whatsappPhone: '',
      role: 'OPERADOR',
      active: false,
      createdByEmail: SUPER_EMAIL,
      createdAt: now,
      updatedAt: now,
    });
  });
}

describe('Premiación La Primera — Firestore RBAC & Security Rules', () => {
  test('1. Unauthenticated requests are denied across all collections', async () => {
    await seedStandardUsers();
    const anonDb = testEnv.unauthenticatedContext().firestore();
    await assertFails(anonDb.collection('system_config').doc('bootstrap').get());
    await assertFails(anonDb.collection('authorized_users').doc(SUPER_EMAIL).get());
    await assertFails(anonDb.collection('authorized_users').get());
    await assertFails(anonDb.collection('lotteries').get());
    await assertFails(anonDb.collection('audit_logs').get());
  });

  test('2. Unverified email tokens (email_verified: false) are rejected', async () => {
    await seedStandardUsers();
    const spoofedDb = ctxFor(SUPER_UID, SUPER_EMAIL, false);
    await assertFails(spoofedDb.collection('system_config').doc('bootstrap').get());
    await assertFails(spoofedDb.collection('authorized_users').doc(SUPER_EMAIL).get());
    await assertFails(spoofedDb.collection('lotteries').get());
  });

  test('3. Single-Superusuario atomic bootstrap works once and permanently locks out second Superusuario', async () => {
    const superDb = ctxFor(SUPER_UID, SUPER_EMAIL);
    const now = pastDate();

    // First atomic bootstrap succeeds
    const batch = superDb.batch();
    batch.set(superDb.collection('system_config').doc('bootstrap'), {
      superuserEmail: SUPER_EMAIL,
      superuserUid: SUPER_UID,
      claimedAt: now,
    });
    batch.set(superDb.collection('authorized_users').doc(SUPER_EMAIL), {
      email: SUPER_EMAIL,
      fullName: 'Super Admin Inicial',
      whatsappPhone: '',
      role: 'SUPERUSER',
      active: true,
      createdByEmail: SUPER_EMAIL,
      createdAt: now,
      updatedAt: now,
    });
    await assertSucceeds(batch.commit());

    // Second user attempting bootstrap fails
    const outsiderDb = ctxFor(OUTSIDER_UID, OUTSIDER_EMAIL);
    const secondBatch = outsiderDb.batch();
    secondBatch.set(outsiderDb.collection('system_config').doc('bootstrap'), {
      superuserEmail: OUTSIDER_EMAIL,
      superuserUid: OUTSIDER_UID,
      claimedAt: now,
    });
    secondBatch.set(outsiderDb.collection('authorized_users').doc(OUTSIDER_EMAIL), {
      email: OUTSIDER_EMAIL,
      fullName: 'Intruso',
      whatsappPhone: '',
      role: 'SUPERUSER',
      active: true,
      createdByEmail: OUTSIDER_EMAIL,
      createdAt: now,
      updatedAt: now,
    });
    await assertFails(secondBatch.commit());

    // Even Superusuario cannot create a second SUPERUSER
    await assertFails(
      superDb.collection('authorized_users').doc(SUP_EMAIL).set({
        email: SUP_EMAIL,
        fullName: 'Segundo Super',
        whatsappPhone: '',
        role: 'SUPERUSER',
        active: true,
        createdByEmail: SUPER_EMAIL,
        createdAt: now,
        updatedAt: now,
      })
    );

    // Bootstrap doc cannot be updated or deleted
    await assertFails(
      superDb.collection('system_config').doc('bootstrap').update({ superuserEmail: SUP_EMAIL })
    );
    await assertFails(superDb.collection('system_config').doc('bootstrap').delete());
  });

  test('4. PII isolation & RBAC on authorized_users', async () => {
    await seedStandardUsers();
    const superDb = ctxFor(SUPER_UID, SUPER_EMAIL);
    const supDb = ctxFor(SUP_UID, SUP_EMAIL);
    const opDb = ctxFor(OP_UID, OP_EMAIL);

    // Operador & Supervisor can read ONLY their own record, never others or list
    await assertSucceeds(opDb.collection('authorized_users').doc(OP_EMAIL).get());
    await assertFails(opDb.collection('authorized_users').doc(SUP_EMAIL).get());
    await assertFails(opDb.collection('authorized_users').get());

    await assertSucceeds(supDb.collection('authorized_users').doc(SUP_EMAIL).get());
    await assertFails(supDb.collection('authorized_users').doc(OP_EMAIL).get());
    await assertFails(supDb.collection('authorized_users').get());

    // Supervisor & Operador cannot create, update, or delete users
    const now = pastDate();
    await assertFails(
      supDb.collection('authorized_users').doc('nuevo@laprimera.do').set({
        email: 'nuevo@laprimera.do',
        fullName: 'Nuevo',
        whatsappPhone: '',
        role: 'OPERADOR',
        active: true,
        createdByEmail: SUP_EMAIL,
        createdAt: now,
        updatedAt: now,
      })
    );
    await assertFails(
      opDb.collection('authorized_users').doc(OP_EMAIL).update({ role: 'SUPERUSER', updatedAt: now })
    );

    // Superusuario can list, create Supervisor/Operador, update, toggle active, and delete
    await assertSucceeds(superDb.collection('authorized_users').get());
    await assertSucceeds(
      superDb.collection('authorized_users').doc('nuevo@laprimera.do').set({
        email: 'nuevo@laprimera.do',
        fullName: 'Nuevo Operador',
        whatsappPhone: '+18095559999',
        role: 'OPERADOR',
        active: true,
        createdByEmail: SUPER_EMAIL,
        createdAt: now,
        updatedAt: now,
      })
    );
    await assertSucceeds(
      superDb.collection('authorized_users').doc('nuevo@laprimera.do').update({
        fullName: 'Nuevo Supervisor',
        whatsappPhone: '+18095558888',
        role: 'SUPERVISOR',
        active: false,
        updatedAt: pastDate(),
      })
    );
    // Cannot promote existing user to SUPERUSER
    await assertFails(
      superDb.collection('authorized_users').doc('nuevo@laprimera.do').update({
        role: 'SUPERUSER',
        updatedAt: pastDate(),
      })
    );
    // Cannot deactivate or delete the sole SUPERUSER
    await assertFails(
      superDb.collection('authorized_users').doc(SUPER_EMAIL).update({
        active: false,
        updatedAt: pastDate(),
      })
    );
    await assertFails(superDb.collection('authorized_users').doc(SUPER_EMAIL).delete());
    // Can delete non-superuser
    await assertSucceeds(superDb.collection('authorized_users').doc('nuevo@laprimera.do').delete());
  });

  test('5. Lotteries CRUD is restricted to Superusuario; active roles can read; inactive denied', async () => {
    await seedStandardUsers();
    const superDb = ctxFor(SUPER_UID, SUPER_EMAIL);
    const supDb = ctxFor(SUP_UID, SUP_EMAIL);
    const opDb = ctxFor(OP_UID, OP_EMAIL);
    const inactiveDb = ctxFor(INACTIVE_UID, INACTIVE_EMAIL);

    // Superusuario creates lottery
    const payload = validLotteryPayload(101);
    await assertSucceeds(superDb.collection('lotteries').doc('101').set(payload));

    // Active Supervisor & Operador can read
    await assertSucceeds(supDb.collection('lotteries').doc('101').get());
    await assertSucceeds(opDb.collection('lotteries').get());

    // Inactive user cannot read
    await assertFails(inactiveDb.collection('lotteries').get());

    // Supervisor & Operador cannot create, update, or delete
    await assertFails(supDb.collection('lotteries').doc('102').set(validLotteryPayload(102)));
    await assertFails(
      supDb.collection('lotteries').doc('101').update({ enabled: false, updatedAt: pastDate() })
    );
    await assertFails(opDb.collection('lotteries').doc('101').delete());

    // Superusuario can update and delete
    await assertSucceeds(
      superDb.collection('lotteries').doc('101').update({
        name: 'La Primera Mediodía Editada',
        leadAlertMinutes: 5,
        soundPolicyOverride: 'SILENT_LIGHT_ONLY',
        escalationOverrideSeconds: 90,
        updatedByEmail: SUPER_EMAIL,
        updatedAt: pastDate(),
      })
    );
    await assertSucceeds(superDb.collection('lotteries').doc('101').delete());
  });

  test('6. Audit logs RBAC: create, confirm, dispatch update, and role-scoped list queries', async () => {
    await seedStandardUsers();
    const superDb = ctxFor(SUPER_UID, SUPER_EMAIL);
    const supDb = ctxFor(SUP_UID, SUP_EMAIL);
    const opDb = ctxFor(OP_UID, OP_EMAIL);

    const auditId = 'audit_1735400000000_2_12_00';

    // Operador cannot spoof userId
    await assertFails(opDb.collection('audit_logs').doc(auditId).set(validAuditPayload(SUP_UID)));

    // Operador creates own audit log
    await assertSucceeds(opDb.collection('audit_logs').doc(auditId).set(validAuditPayload(OP_UID)));

    // Operador confirms with own email
    await assertSucceeds(
      opDb.collection('audit_logs').doc(auditId).update({
        confirmedAtMillis: Date.now() - 2000,
        responseSeconds: 8,
        confirmedByEmail: OP_EMAIL,
        confirmedByRole: 'OPERADOR',
        updatedAt: pastDate(),
      })
    );

    // Operador cannot spoof another user's email on confirm
    await assertFails(
      opDb.collection('audit_logs').doc(auditId).update({
        confirmedAtMillis: Date.now() - 1000,
        responseSeconds: 9,
        confirmedByEmail: SUP_EMAIL,
        confirmedByRole: 'SUPERVISOR',
        updatedAt: pastDate(),
      })
    );

    // Operador updates WhatsApp dispatch status on own log
    await assertSucceeds(
      opDb.collection('audit_logs').doc(auditId).update({
        whatsappStatus: 'ENVIADO_AUTO',
        whatsappDetail: 'Enviado correctamente',
        targetContact: 'Monitor (+18095550101)',
        updatedAt: pastDate(),
      })
    );

    // Supervisor can also update WhatsApp dispatch status on Operador's log
    await assertSucceeds(
      supDb.collection('audit_logs').doc(auditId).update({
        whatsappStatus: 'WHATSAPP_DIRECTO',
        whatsappDetail: 'Confirmado por supervisor',
        targetContact: 'Supervisor (+18095550002)',
        updatedAt: pastDate(),
      })
    );

    // Operador list query must be scoped to userId == uid
    await assertSucceeds(
      opDb.collection('audit_logs').where('userId', '==', OP_UID).limit(50).get()
    );
    await assertFails(opDb.collection('audit_logs').limit(50).get());

    // Supervisor & Superusuario can list all audit logs
    await assertSucceeds(
      supDb.collection('audit_logs').orderBy('triggeredAtMillis', 'desc').limit(100).get()
    );
    await assertSucceeds(
      superDb.collection('audit_logs').orderBy('triggeredAtMillis', 'desc').limit(100).get()
    );

    // Only Superusuario can delete audit logs
    await assertFails(supDb.collection('audit_logs').doc(auditId).delete());
    await assertSucceeds(superDb.collection('audit_logs').doc(auditId).delete());
  });

  test('7. Schema hardening: shadow fields, immutable createdAt, and future timestamps are rejected', async () => {
    await seedStandardUsers();
    const superDb = ctxFor(SUPER_UID, SUPER_EMAIL);
    const opDb = ctxFor(OP_UID, OP_EMAIL);

    // Shadow field on lotteries
    await assertFails(
      superDb.collection('lotteries').doc('201').set({
        ...validLotteryPayload(201),
        injectedField: 'hack',
      })
    );

    // Future timestamp on lotteries
    await assertFails(
      superDb.collection('lotteries').doc('202').set({
        ...validLotteryPayload(202),
        createdAt: futureDate(),
      })
    );

    // Immutable createdAt on lottery update
    await assertSucceeds(superDb.collection('lotteries').doc('203').set(validLotteryPayload(203)));
    await assertFails(
      superDb.collection('lotteries').doc('203').update({
        createdAt: pastDate(),
        updatedAt: pastDate(),
      })
    );

    // Shadow field on audit_logs
    await assertFails(
      opDb.collection('audit_logs').doc('audit_bad_1').set({
        ...validAuditPayload(OP_UID),
        extraKey: true,
      })
    );
  });
});
