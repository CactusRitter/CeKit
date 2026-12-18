# Traspaso de la sesión «Ce Kit» (2026-12-18)

Para retomar tras `/clear`. Lee también `CLAUDE.md` de `Ce/` y `docs/PLAN_COMUN.md`.

## Quién soy
Sesión «Ce Kit: módulos comunes», lanzada por «Ce Líder» (`local_b7aafb42-6a3f-45fc-8dac-f868a2852636`), que transmite lo que pide César. Mantengo CeKit (submódulo `CeKit` en Cemail/Cenotes/Cehome, `android/CeKit` en Celander) y publico versiones de las apps solo cuando Líder lo ordena. Al cerrar cada bloque: resumen ≤6 líneas a Líder con `SendMessage` y luego UNA sola línea de cierre.

## Encargo actual (Líder, 2026-12-18)
César: «Tiene que ser igual; todo lo que sea igual debe usar la misma base». Pasar a CeKit lo que las 4 apps hacen por su cuenta. Inventario de Líder: `Ce/docs/INVENTARIO_COMUN.md`. Mi plan por pasos: `CeKit/docs/PLAN_COMUN.md` (12 pasos, con app de referencia y apps que copian).

## Hecho
- CeKit main 8d3592a (de Líder): `Centered`, `CeSizes.maxContentWidth`, `Dockable`, `CommonSettings.settingsDock`.
- CeKit main 1c30ab8 (mío): paso 1 → `SettingsShell(route,title,depth,onBack,dock,onDock,overlay,page)` en `kit/.../ui/settings/SettingsShell.kt`, `rememberRawText(resId)`, string `settings_back` en/es/de. Compila (`./gradlew.bat :kit:compileDebugKotlin`). NINGUNA app migrada, nada probado en emulador.

## Siguiente
1. Esperar a que Líder suba sus cambios sin commitear de Dockable en las apps (le pedí aviso por SendMessage; si no llega, mirar `git status` de cada app: no tocar archivos suyos a medias).
2. Migrar al shell: Cehome primero (`app/.../ui/SettingsScreen.kt`, la más corta; bloque de ~50 líneas Column/GlassPill/AnimatedContent), luego Cenotes, Cemail y Celander (Celander tiene SettingsScaffold/LazyColumn distinto: unificar lo común). Cada app: borrar su copia y `rememberChangelog()` → `rememberRawText(R.raw.changelog)`.
3. Probar en emulador (`ANDROID_SERIAL=emulator-5554`, turno `emu-lock.ps1 acquire CeKit`, release al acabar; Cemail-/Cenotes-style `scripts/emulator.ps1 start`): Ajustes abre, página→subpágina→atrás, diálogo en `overlay`, flechas del Dockable en tableta si hay ancho.
4. Después pasos 2…12 de PLAN_COMUN.md (CeHeader de Cemail, snackbar/EmptyState de Celander, TwoPane de Cenotes, DrawerRow…). Un paso = un commit en CeKit (push `git push origin HEAD:main` desde el submódulo; está en HEAD desacoplado) + migrar apps + subir el puntero del submódulo en cada app.
5. Actualizar `docs/FUNCIONES.md` de CeKit en el mismo commit que cada pieza nueva.

## Reglas que no olvidar
- Sin textos en el código (values, values-es, values-de; alemán «du»). Sin publicar versiones (lo dice Líder). Nunca push a `upstream` de Celander. No tocar el OPPO. `installDebug` siempre con ANDROID_SERIAL.
- No hago commits en archivos de apps que Líder tenga a medias.
- El estudio de agentes (Sonnet) está resumido en PLAN_COMUN.md; no repetirlo.
