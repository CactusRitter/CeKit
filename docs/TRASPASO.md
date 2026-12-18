# Traspaso de la sesión «Ce Kit» (2026-12-18, tras el paso 12)

## Quién soy
Sesión «Ce Kit: módulos comunes», lanzada por «Ce Líder» (`local_b7aafb42-6a3f-45fc-8dac-f868a2852636`, SendMessage). Meta de César: «todo lo que sea igual debe usar la misma base». Plan: `docs/PLAN_COMUN.md` (un paso = un commit en CeKit, luego cada app sube el puntero y commitea). Desarrollo CeKit en el clon de Cemail (`Cemail\CeKit`); publicar: `git fetch; git rebase origin/main; git push origin HEAD:main`, luego `git fetch; git checkout <hash>` en los clones de Cenotes, Cehome y `Celander\android\CeKit`.

## Estado (todo commiteado y subido; sin publicar desde Cemail 2.10.8, Cenotes 2.4.5, Celander 2.5.4, Cehome 1.2.0)
Hechos: pasos 1-9 y 12 (CeKit hasta `022a7a2`; docs al día). Aplazado: 10. Pendiente: 11.
- **10 SlidingPill (aplazado)**: Cenotes `LayoutPill` (NotesListScreen.kt ~l.1000) usa huecos fijos de 52dp con `detectHorizontalDragGestures`; Celander `NavigationPill.kt` usa segmentos medidos (`SegmentBounds`), ancla durante el arrastre, anchura variable y `awaitEachGesture`. Unificar cambia el arrastre y requiere probarlo con el dedo en emulador. Solo si César lo pide.
- **11 Backup común (no empezado, el mayor)**: ya estudiado: Celander `settings/BackupPage.kt` (219 l.) tiene `BackupController` (run, openCreate, onPicked, export, importIcs, restore), `rememberBackupController`, `BackupPage`, `BackupDialogs`; `settings/Backup.kt` (126 l.) la lógica. Cemail: `data/backup/Backup.kt` (365 l.) + `ui/settings/BackupUi.kt` (159). Cenotes: `data/Backup.kt` (289) + UI en `ui/SettingsScreen.kt` (RestoreRow ya en el kit). Idea: kit con `BackupController` genérico + `BackupPage`/`BackupDialogs` con ranuras (qué se incluye: ajustes, datos, imágenes…); la lógica de datos sigue en cada app. Reglas de César: sin compatibilidad hacia atrás, pero las copias reales no deben perderse; probar crear y restaurar con datos de prueba en emulador y decir qué no se pudo probar.

## Decisiones tomadas (Líder/César)
- SectionTitle común = el de Cemail (labelLarge, primario, sin mayúsculas). WelcomeCard común con medidas de Celander (la de Cenotes cambia, anotado en su «Sin publicar»).
- Celander: `git branch -u origin/ce/estilo-ce` fijado (el release.ps1 hace `git push` simple); nunca push a `upstream`.
- Cehome: no tocar `ui/DetailFrame.kt` ni «Ventana del aparato» sin avisar a Líder.

## Lo no probado (a decir a César)
Nada de los pasos 6-9 y 12 se ha probado en emulador (solo compila): es/de, tabletas en Cehome/Celander, Toasts→snackbar nunca vistos en pantalla.

## Reglas que no olvidar
- Sin textos en el código (values, values-es, values-de; alemán «du»). Sin publicar versiones (lo dice Líder/César). Nunca push a `upstream` de Celander. No tocar el OPPO. `installDebug` siempre con `ANDROID_SERIAL=emulator-5554` y turno `emu-lock.ps1 acquire CeKit` / `release CeKit`.
- Actualizar `docs/FUNCIONES.md` en el mismo commit que cada pieza nueva. Resumen de ≤6 líneas a Líder al cerrar cada paso; ahorrar tokens (docs/AHORRO.md).
- No usar `git add` con rutas que no existan en el repo (falla entero): usar `git add -u`.
