# Kosking
App Kosking - Marketplace local

## Entornos (dev y prod)

| | Debug | Release |
|---|---|---|
| Paquete | `com.kosking.app.debug` ("Kosking Dev") | `com.kosking.app` ("Kosking") |
| Firebase | `kosking-dev` | `kosking-prod` (usuarios reales) |
| `google-services.json` | `app/src/debug/` | `app/src/release/` |

Los dos `google-services.json` no están en git: se descargan de la consola de Firebase de cada proyecto
y cada uno debe incluir la app de su paquete, con la huella SHA-1 de su firma (debug o release).
Ambas apps pueden estar instaladas a la vez.

Firebase CLI (los alias están en `.firebaserc`; indicá siempre el proyecto):

    firebase deploy --only firestore:rules --project dev
    firebase deploy --only firestore:rules --project prod

Antes de publicar: subir `versionCode` en `app/build.gradle.kts`, probar el release contra prod y
desplegar primero las reglas a dev.
