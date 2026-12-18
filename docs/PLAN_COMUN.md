# Plan: piezas comunes a CeKit (2026-12-18)

Base: `Ce/docs/INVENTARIO_COMUN.md` + estudio de agentes. M = Cemail, N = Cenotes, L = Celander, H = Cehome.
Un paso = una pieza en CeKit, una app de referencia (de donde se saca) y las que copian (migran y borran su copia).

| # | Pieza (API en CeKit) | Referencia | Migran | Estado |
|---|---|---|---|---|
| 1 | `SettingsShell` (píldora atrás+título, transición por profundidad, columna con scroll, Dockable, `overlay` para diálogos) + `rememberRawText(R.raw.changelog)` | H/N (idénticas) | M, N, H, y L (sustituye `SettingsScaffold` en lo común: píldora, scroll, transición) | H, N, M y L (pantalla principal) migradas; L: AccountsScreen y CalendarsScreen aún con SettingsScaffold |
| 2 | `CeHeader(start, title, end, subtitle?)` | M (`CenteredHeader`, único que centra de verdad) | N, L (`HomeTopBar`), H | pendiente |
| 3 | `GlassSnackbarHost` + `SnackbarManager` + `EmptyState` | L (`ui/Feedback.kt`) | M (UndoBar, 7 Toast), N (Material SnackbarHost + 6 Toast), H | M, N, L migrados a GlassSnackbarHost+EmptyState (undo). Pendiente: los Toast (7 M, 6 N) y Cehome |
| 4 | `TwoPane<K>(list, openKey, emptyIcon, emptyText, pane)` + usar `WindowTokens.expandedWidth` | N (`ui/Panes.kt`) | M; luego L y H si quieren tableta | M y N hechos (kit TwoPane, 2d93c7e); L y H no |
| 5 | `DrawerRow` / `DrawerSettingsButton` (y que M use `GlassDrawerSheet`) | L (`HomeDrawer.kt`) | M, N, H | M, N, L hechos (a1a0b66); H hecho |
| 6 | Filas de ajustes con resumen/elección/divisor/título de grupo (`SettingsRow`, `SettingsChoiceRow`, `SettingsGroup`) | L | M, N, H cuando las necesiten | L hecho (4605eca); M, N, H aún no las usan |
| 7 | `SectionTitle`/`TextAction` únicos; `RestoreRow`, `WelcomeCard` con ranuras | M / N / L | todas | hecho: SectionTitle (el de Cemail es el común), TextAction, RestoreRow, WelcomeCard (812bc47) |
| 8 | Iconos: `Icons.kt` de L (= copia de N) a `KitIcons`; quitar redefiniciones de M y H | N | todas | hecho en N, L, H (d97962b); Cemail tiene su propio juego (CemailIcons), sin duplicados con el kit |
| 9 | `DateTimeDialog` | N (= M al 90 %) | M | hecho (022a7a2) |
| 10 | `SlidingPill` (arrastre de la píldora inferior) | N/L | N, L | HECHO en N y L: segmentos medidos con ancla (el mecanismo de L) en el kit; con huecos iguales es el de N. Probado con arrastre real en emulador, S26 y tableta |
| 11 | Backup: UI común (`BackupController`, `BackupPage`, `BackupDialogs` en `ui/settings/BackupUi.kt`) | L | N, L; M después | HECHO en L y N (a27bf1c, probado en emulador: guardar y restaurar). M HECHO (modo sin secciones: restauración simple; «cuentas por añadir» sigue en Cemail). Nota: el estado de los diálogos ya no se guarda al girar la pantalla (N lo hacía con rememberSaveable) |
| 12 | `setSettingsDock` vía `CommonKeys` | H | M, N, L | hecho en M, N y H; L guarda en DataStore y no usa CommonKeys |

Normas: textos solo en `values`/`values-es`/`values-de`; sin publicar; cada paso se prueba en emulador con la app migrada antes de cerrarlo.
