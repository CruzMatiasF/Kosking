const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");
const { google } = require("googleapis");

initializeApp();
const db = getFirestore();

// ── Validación de compra de Google Play ──────────────────────────────────────
//
// TODO: Activar cuando se tenga plan Blaze y se haya subido la app a Google Play.
//
// Pasos para activar:
//   1. Actualizar a plan Blaze en Firebase Console.
//   2. Crear una Service Account en Google Cloud Console con el rol
//      "Service Account Token Creator" y el permiso de Google Play Android Developer API.
//   3. Descargar el JSON de la service account y guardarlo como
//      functions/service-account.json (NO subir a git — está en .gitignore).
//   4. En Google Play Console → Configuración → Acceso a API → vincular el proyecto
//      de Google Cloud y darle acceso a la service account.
//   5. Cambiar PACKAGE_NAME por el package real de la app.
//   6. En BillingManager.kt: reemplazar la llamada directa a localVm.activarPlan()
//      por una llamada a esta Cloud Function (ver comentario TODO en ese archivo).
//   7. Desplegar: firebase deploy --only functions
//
const PACKAGE_NAME = "com.kosking.app"; // ← cambiar si el package cambia

exports.validarCompra = onCall({ region: "us-central1" }, async (request) => {
  // Solo usuarios autenticados pueden llamar esta función
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Se requiere autenticación.");
  }

  const { purchaseToken, productId, localId } = request.data;

  if (!purchaseToken || !productId || !localId) {
    throw new HttpsError("invalid-argument", "Faltan parámetros: purchaseToken, productId, localId.");
  }

  // Verificar que el localId pertenece al usuario autenticado
  const localSnap = await db.collection("locales").doc(localId).get();
  if (!localSnap.exists) {
    throw new HttpsError("not-found", "Local no encontrado.");
  }
  if (localSnap.data().duenoUid !== request.auth.uid) {
    throw new HttpsError("permission-denied", "Este local no pertenece al usuario.");
  }

  // Autenticar con Google Play Developer API usando la service account
  const auth = new google.auth.GoogleAuth({
    keyFile: "./service-account.json",
    scopes: ["https://www.googleapis.com/auth/androidpublisher"],
  });
  const androidPublisher = google.androidpublisher({ version: "v3", auth });

  let subscriptionData;
  try {
    const response = await androidPublisher.purchases.subscriptions.get({
      packageName: PACKAGE_NAME,
      subscriptionId: productId,
      token: purchaseToken,
    });
    subscriptionData = response.data;
  } catch (e) {
    throw new HttpsError("invalid-argument", "El token de compra no es válido o ya expiró.");
  }

  // paymentState: 1 = pagado, 2 = período de gracia
  const pagado = subscriptionData.paymentState === 1 || subscriptionData.paymentState === 2;
  if (!pagado) {
    throw new HttpsError("failed-precondition", "La suscripción no está activa.");
  }

  const venceMs = Number(subscriptionData.expiryTimeMillis);

  // Escribir el estado en Firestore — solo el servidor escribe esto
  await db.collection("locales").doc(localId).update({
    planPago: true,
    purchaseToken,
    planProductId: productId,
    planVenceMs: venceMs,
    planActivadoEn: Date.now(),
  });

  return { ok: true, venceMs };
});

// ── Notificación al dueño cuando se anota un fiado o pago ────────────────────
exports.notificarMovimiento = onDocumentCreated(
  "movimientos/{movId}",
  async (event) => {
    const mov = event.data.data();
    if (!mov || mov.anulado) return;

    const { localId, tipo, monto, producto, anotadoPorNombre } = mov;

    const localSnap = await db.collection("locales").doc(localId).get();
    if (!localSnap.exists) return;
    const { nombre, duenoUid } = localSnap.data();
    if (!duenoUid) return;

    const usuarioSnap = await db.collection("usuarios").doc(duenoUid).get();
    const token = usuarioSnap.exists ? usuarioSnap.data().fcmToken : null;
    if (!token) return;

    const nombreLocal = nombre || "Tu local";
    const montoStr = `$${Number(monto).toFixed(2)}`;
    const quien = anotadoPorNombre ? ` · por ${anotadoPorNombre}` : "";

    let titulo, cuerpo;
    if (tipo === "cargo") {
      titulo = `Nuevo fiado en ${nombreLocal}`;
      cuerpo = producto ? `${producto} — ${montoStr}${quien}` : `${montoStr}${quien}`;
    } else {
      titulo = `Pago registrado en ${nombreLocal}`;
      cuerpo = `${montoStr} registrado${quien}`;
    }

    await getMessaging().sendEachForMulticast({
      tokens: [token],
      notification: { title: titulo, body: cuerpo },
      android: {
        priority: "high",
        notification: { channelId: "kosking_general" },
      },
    });
  }
);
