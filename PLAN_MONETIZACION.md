# Plan de Monetización — Kosking

> App dirigida a kioscos de barrio y locales pequeños.
> Usuario típico: 40-60 años, poco técnico, usa libreta de papel hoy.

---

## Modelo de negocio

**Freemium con conversión por fricción gradual.**
Sin pantallas de "plan gratis / plan pago" en ningún lado de la app.
El usuario usa libremente hasta que toca un límite natural — ahí aparece la oferta.

---

## Planes

### Plan Gratis (siempre, sin límite de tiempo)
- Calculadora de precios
- Gestión de productos
- Fiado con hasta **10 clientes**
- Historial **completo** (sin límite de días)
- Anotación manual

### Plan Pago (~$2.500-3.000 ARS/mes)
- Todo lo gratis, más:
- Clientes ilimitados
- Escáner QR / código de barras
- Equipo (empleados)
- Exportar PDF
- Enviar resumen por WhatsApp

**Nota:** el precio se muestra siempre en pesos argentinos, nunca en USD.
Actualizar el precio en la web cuando haya inflación significativa.

---

## Lógica de conversión — fricciones en orden de impacto

No un solo muro. Varios momentos de dolor distribuidos.
Cada uno solo empuja un poco. Juntos convierten.

| # | Fricción | Por qué impacta |
|---|----------|-----------------|
| 1 | Llega al cliente 11 | Convierte en la primera semana — todo kiosco tiene más de 10 |
| 2 | Quiere usar el escáner | Muchos kioscos ya tienen productos con código de barras |
| 3 | Quiere enviar resumen por WhatsApp | Muy usado para cobrar deudas |
| 4 | Quiere agregar un empleado | Si tiene empleados, lo necesita sí o sí |
| 5 | Quiere exportar PDF | Menos urgente pero útil para los más organizados |

**Clave:** nunca mostrar estas fricciones proactivamente.
Solo cuando el usuario *toca* algo bloqueado → pantalla de activación.

---

## Reglas de UX que no se negocian

1. **Nunca** mostrar "plan gratis / plan pago" en ningún lugar de la app
2. **Nunca** banners, popups ni notificaciones de upgrade
3. Cuando llega al límite: mensaje **positivo**, no un error
   - ❌ "Límite alcanzado. Actualizá tu plan."
   - ✅ "Ya tenés 10 clientes en Kosking 🎉 Activá tu local para seguir creciendo."
4. Precio siempre en **pesos argentinos**
5. En Ajustes agregar: *"Tus datos están guardados en la nube y no se pierden si cambiás de celular."*
6. Los empleados **nunca pagan** — solo el dueño activa el plan

---

## Cambios técnicos — en orden de prioridad

### PASO 1 — Bajar límite de clientes a 10
**Archivos:**
- `ClientesViewModel.kt:139` → `LIMITE_CLIENTES_GRATIS = 10`
- `firestore.rules:41` → `LIMITE_GRATIS() { return 10; }`

Cambiar también el mensaje de error por uno positivo (ver regla #3).

---

### PASO 2 — Campo `planPago` en el modelo + helper
`Local.kt` no tiene el campo todavía.

**Cambios:**
- `Local.kt` → agregar `val planPago: Boolean = false`
- Crear extensión: `val Local?.tienePlan: Boolean get() = this?.planPago == true`
- `LocalViewModel` ya expone `localData: StateFlow<Local?>` → usarlo en la UI

---

### PASO 3 — Bloquear escáner
**Archivos:**
- `TabCuaderno.kt` (botón escáner) → chequear `tienePlan` antes de navegar
- `EscanerWidget.kt` → mismo chequeo
- Si no tiene plan → navegar a `PantallaActivarPlan`

---

### PASO 4 — Bloquear WhatsApp
**Archivos:**
- Botones de WA en detalle cliente → chequear `tienePlan`
- `WhatsAppUtil` → no cambiar, el chequeo va en la UI

---

### PASO 5 — Bloquear equipo (empleados)
**Archivos:**
- `TabEquipo.kt` → si `!tienePlan` mostrar estado bloqueado con CTA
- `DialogInvitarEmpleado.kt` → bloquear antes de abrir

---

### PASO 6 — Bloquear PDF
**Archivos:**
- `PantallaExportar.kt` → chequear `tienePlan` antes de generar

---

### PASO 7 — Pantalla `PantallaActivarPlan`
Pantalla simple que muestra:
- Qué funciones desbloquea (lista corta y visual)
- El precio en pesos
- Botón "Activar mi local" → abre la web de pago en el navegador

**Nueva ruta:** `Rutas.ACTIVAR_PLAN = "activar_plan"`

---

### PASO 8 — Web de pago + Cloud Function
**Fuera de la app:**
- Web mínima con MercadoPago
- Al pagar → Cloud Function setea `planPago = true` en `/locales/{localId}`
- La app lo detecta automáticamente via el listener de `localData`

**En la app:**
- `PantallaActivarPlan` abre la URL con `localId` como parámetro
- Cuando el usuario vuelve, `localData.planPago = true` ya está — sin hacer nada más

---

### PASO 9 — Mensaje de seguridad en Ajustes
En `PantallaConfiguracion.kt` o `PantallaAcercaDe.kt`:
> *"Tus datos están guardados en la nube de forma segura. No se pierden si cambiás o perdés tu celular."*

---

### PASO 10 — Onboarding (último)
Una vez validado con usuarios reales.
Guiar al dueño a registrar su primer cliente y anotar su primer fiado en 2 minutos.

---

## Estado actual del código

| Qué | Archivo | Estado |
|-----|---------|--------|
| Límite clientes (app) | `ClientesViewModel.kt:139` | 150 → cambiar a 10 |
| Límite clientes (server) | `firestore.rules:41` | 150 → cambiar a 10 |
| `planActivo` check (server) | `firestore.rules:33` | ✅ ya chequea `planPago` |
| `planPago` en modelo | `Local.kt` | ❌ falta agregar el campo |
| `localData` expuesto | `LocalViewModel.kt` | ✅ ya disponible |
| Escáner | `TabCuaderno.kt`, `EscanerWidget.kt` | ❌ sin chequeo de plan |
| WhatsApp | detalle cliente | ❌ sin chequeo de plan |
| Equipo | `TabEquipo.kt` | ❌ sin chequeo de plan |
| PDF | `PantallaExportar.kt` | ❌ sin chequeo de plan |
| `PantallaActivarPlan` | — | ❌ no existe todavía |
| Mensaje seguridad datos | `PantallaConfiguracion.kt` | ❌ no existe todavía |
