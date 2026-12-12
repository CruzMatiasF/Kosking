const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");

initializeApp();
const db = getFirestore();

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
