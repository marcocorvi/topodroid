# Plan: Separating PLAN and PROFILE Sketches

**Status:** planning only; no code has been changed.
**Target:** a single upstream release, delivered as a series of small PRs.
**Later mission (C):** separate screens or tabs for plan and profile. This plan (B) prepares the code for it.
In C, plan and profile are chosen **independently**: e.g. open profile `sA` with plan `p3`, then switch the plan to `p1`, then the profile to `sC`. "Partners" exist only in storage (`DataHelper` pairs), never in the drawing code.

---

## 1. Background

### 1.1 How sketches work today
- A "sketch" is always a **pair** of rows in the `plots` table of the survey database. `TopoDroidApp.insert2dPlot` creates both rows:
  - `<name>p`: type `PLOT_PLAN`
  - `<name>s`: type `PLOT_EXTENDED` or `PLOT_PROJECTED`
- The two rows are inserted one after the other. Their ids are consecutive in practice, but nothing guarantees it.
- `DrawingWindow` loads **both views at once**:
  - It holds a slot for each: `mPlot1/mPid1/mName1/mFullName1` for the plan, and `mPlot2/...` for the profile.
  - `DrawingSurface` has static `mCommandManager1` (plan), `mCommandManager2` (profile) and `mCommandManager3` (x-section).
  - Switching between views (`switchPlotType`) swaps slots in memory. It is instant.

### 1.2 Where the code depends on the pair (from the code review)
| Kind of dependency | Where |
|---|---|
| Builds the partner's name from a suffix (`name+"p"`, `name+"s"`) | `ShotWindow`, `DrawingWindow`, `PlotNewDialog`, `TopoDroidApp` |
| Assumes the profile id is the plan id + 1 | `ShotWindow.makeNewPlot` (`mPIDs = mPIDp + 1L`, already marked FIXME), `DataHelper.undeletePlot` (`pid+1`) |
| Pairs rows by their position in a list | `UndeleteDialog` (`k`/`k+1`, requires an even count), `PlotListDialog` (builds the list from profile rows and adds a phantom plan entry for each), `ScrapOutlineDialog` |
| Requires both rows to exist | `DrawingWindow.loadFiles` (closes the window if either is missing), `ShotWindow.startExistingPlot` (crashes with an NPE on `plot2` when the profile is missing), `switchNameAndType` (crashes with an NPE on `p1` when the plan is missing) |
| Uses both views without null checks | `DrawingWindow`: about 45 uses of `mPlot2` and about 35 of `mPlot1`. `DrawingSurface`: about 9 methods use both managers (`clearShotsAndStations`, `setCurrentStation`, `resetFixedPaint`, `linkAllSections`, `shiftXSections`, …) |
| Survey calculation always starts from the plan's start station | `new TDNum(list, mPlot1.start, …)` at `DrawingWindow` 4047, 4377, 8835, 11201 |
| Pair-wide actions | rename, delete, duplicate, split, `setPlotOrigin` (updates both start stations) |

### 1.3 Facts that constrain the design
- **Archives:** `Archiver` rejects an archive whose `DATABASE_VERSION` is newer than the reader's. A schema change would therefore make new archives unreadable by older releases.
- **Live database:** the survey DB is in public `Documents/TDX/` and survives uninstall, so an older release installed later opens the same live DB directly.
- **What an archive keeps:** ids, status and `nick` survive an archive round trip. Ids are written explicitly in the dump.
- **The `nick` column** is used only for x-section comments. For plan and profile rows it is never shown, never exported, and never read back from `.tdr` files.
- **X-sections link to their parent sketch by name,** stored in the `hide` column when x-sections are not shared. Photos and audio link to the plot **id**.
- **Static managers and cache:** `DrawingSurface` managers are static, and sketches are cached (`mPlotCache` is on by default). A manager that is not reset can still hold another sketch's drawing.
- **Setting levels:** the TESTER level is checked in code with `TDLevel.overExpert` (`overTester` means debug builds only).

---

## 2. Requirements

| # | Requirement |
|---|---|
| R1 | The user can create a PLAN or a PROFILE on its own. Each keeps its own settings (start station, view/hidden stations, orientation, zoom, projection azimuth). |
| R2 | Plan and profile are fully separate. The code always works with single sketches: each sketch loads on its own and its partner is not loaded, whatever the setting. |
| R3 | Every current feature keeps working, including all exports. Existing surveys behave the same. |
| R4 | Everything ships in **one release**, and data created by it can be opened by **older releases** that don't have this feature. |
| R5 | A boolean setting in the general SKETCH group (`TDPrefKey.mPlot`), at **TESTER** level, lets the user choose. **The setting affects only the UI.** Off = today's UI (pairs, plan/profile switch), built on the new single-sketch code. |
| R6 | Names keep the `p`/`s` suffix. It helps debugging and tells the user the sketch type. |
| R7 | Sketch names are **unique**: no two sketches (plan or profile) share a base name. Pairs (existing ones, and new ones created as "Plan + Profile" or in off mode) are the only exception. |
| R8 | The work is done as small PRs for the TopoDroid maintainer. Existing bugs found along the way go first, as separate PRs. |

The maintainer suggested this order (a suggestion, not a requirement):
1. make the drawing classes handle null views (with `TDLog`);
2. make the exporters handle a missing view (cSurvey writes an empty view);
3. remove the consecutive-id assumption;
4. add the setting (a boolean in the general SKETCH group);
5. add single-sketch DB methods, with the existing pair methods built on top of them;
6. keep the `p`/`s` names.

---

## 3. Design

### 3.1 Principle: tolerant reading, compatible writing
- **In code:** the app always works with **single sketches**, in both settings.
- **In the UI:** the setting chooses how sketches are presented: as pairs (off) or as separate sketches (on).
- **Slot model in `DrawingWindow`:** there is a **plan slot** (`mPlot1`, `mCommandManager1`) and a **profile slot** (`mPlot2`, `mCommandManager2`). Each slot is loaded, replaced or left empty on its own, by pid, through one method (`loadSlot(type, pid)`). The two slots are **not** required to share a base name. Nothing outside `DataHelper` and the off-mode UI uses the word "partner".
  - **At most one plan and one profile are open at a time** (confirmed 2026-12-15). Every combination is valid: none, plan only, profile only, or both, not necessarily a pair. A list of slots (two plans at once) is **not** needed, so the static `DrawingSurface` managers keep their current shape.
  - **Both slots empty** is a valid state (e.g. the open sketch was deleted, or a mission C tab has nothing chosen yet). `DrawingWindow` must not crash or close by itself; today `loadFiles` closes the window when a view is missing, and that check is replaced by per-slot handling.
- **Per-slot survey calculation:** each slot computes station positions from **its own** start station. Today there is one `mNum` (82 uses in `DrawingWindow`) built from `mPlot1.start` (lines 4047, 4377, 8835, 11201); it becomes one `TDNum` per slot, accessed through a helper (`numFor(slot)`).
  - **Shared calculation (performance):** `TDNum` objects are kept in a small cache keyed by **start station + data version** (the data version changes on any shot edit, data download or settings change that affects the reduction). Slots with the same start share one `TDNum`, and reloading a slot reuses it while nothing has changed. Pairs always have the same start (§3.2 rule 4), so the off-mode switch never recomputes, and the cost stays as today. Only a plan and a profile with different starts, open together, compute twice.
- **On disk:** the data always stays in the format older releases understand, complete `p` + `s` pairs.
- **One place:** only `DataHelper` knows about pairs.

### 3.2 Storage rules (enforced only in `DataHelper`)
1. **Every base name has exactly one `p` row and one `s` row.** They are inserted together, one after the other, in **one transaction**, and the ids are checked after inserting.
2. **Companion rows.** A sketch's missing partner is an empty **companion** row.
   - It is marked in `nick` with the ASCII token `~td:companion:1`. The token must never contain `"`, ESC or a line break, because of the archive escaping and the raw SQL in `updatePlotNick`.
   - The new release never writes a `.tdr` file for a companion.
3. **The two rows of a pair always have the same status.** Deleting a sketch never leaves only one row DELETED.
4. **The two rows of a pair always have the same start station.** The companion copies the start station of its real sketch, because older releases calculate both views from the plan's start.
   - **Linked pair** (both views real): changing the start station of one view updates both rows (as `setPlotOrigin` does today, `DrawingWindow.java:1037`). In the new UI the user is told this, and offered Split if they want independent starts.
   - **Existing pairs whose start stations differ** (not expected, but not prevented by older releases): both slots are calculated from the **plan's** start, as today, so existing drawings never shift (R3).
5. **No database version change and no new column.**

### 3.3 Names
- **Unique base names.** A new name is rejected if `<name>p` or `<name>s` already exists, in any status and ignoring case (`DataHelper.hasSurveyPlotName`).
- **Deleted names stay reserved.** A deleted sketch keeps its name, so undelete always works. This is today's behaviour, because `insertPlot` already rejects names used by deleted rows.
- **Pairs** (both views real, same base name: existing ones, and new ones created as "Plan + Profile") are the only exception. In the new UI they appear as two sketches marked **linked**.

### 3.4 Operations (what happens on disk)
The new UI offers these per sketch; the off-mode UI uses the pair versions.
| Operation | What happens on disk |
|---|---|
| Create plan "A" | Insert `Ap` (real) + `As` (companion) |
| Create profile "B" | Insert `Bp` (companion) + `Bs` (real), with the profile type (extended or projected) |
| Create "Plan + Profile" | Insert two real rows: today's pair |
| Delete a single sketch | Both rows get status DELETED. The real row stays unmarked, so undelete restores it |
| Delete one sketch of a linked pair | Its row becomes a **deleted-view companion**: `nick` = `~td:companion:del` (instead of `~td:companion:1`), status stays NORMAL like its partner, and its `.tdr` (and its backups) are **renamed** to `<survey>-<name>.del.tdr`, so that older releases don't load the deleted drawing and the promote rule doesn't bring it back. The name ends in `.tdr` so that an older release importing a new archive still restores it (`Archiver` restores every `*.tdr` entry). The new release's `Archiver` must add these files explicitly (it archives only `<survey>-<name>.tdr` of NORMAL and DELETED rows). Every place that moves plot files by plot name must also move the `.del.tdr` file: survey rename (`TopoDroidApp.renameCurrentSurvey`, which also rewrites scrap names with `DrawingIO.changeTdrFile`), survey split (`DataHelper.transferPlots`), survey delete, sketch rename and Split. Station remap (`SurveyWindow.remapStationNames`) should also update it. Private x-sections of the deleted view are deleted with it (status DELETED) and restored with it. For the user it is a deleted view; on disk it is a normal pair, so older releases still work. Mixed status (one row NORMAL, one DELETED) is not used, because older releases pair rows by status and position (`UndeleteDialog` k/k+1, `undeletePlot` pid+1, `PlotListDialog` built from profile rows) |
| Undelete | Restore the pair, or turn a deleted-view companion back into a real sketch and rename `<survey>-<name>.del.tdr` back to `<survey>-<name>.tdr`. `UndeleteDialog` lists deleted-view companions together with DELETED rows. Plain companions (`~td:companion:1`) are never listed |
| Rename a single sketch | Rename both rows (the companion too) and the real sketch's `.tdr` and backups. Update the x-section parent links. Clear the cached sketch |
| Rename one sketch of a linked pair | Each view is renamed on its own: this **is** a Split with the new name (below), done directly from the rename dialog, without a separate step |
| **Split** (for a linked pair) | Give one sketch a new unique name: insert a new pair (real + companion, one after the other), move the `.tdr` and backups, update the x-section parent links (`hide` and the `-<parent>` suffix), move the photo and audio links to the new id, turn the old row into a companion, and clear the cache. All in one transaction. It is reached by renaming one sketch of a linked pair |
| Duplicate a single sketch | Insert a new pair (real + companion) with a new unique name, copy the `.tdr`. Private x-sections are copied as today's duplicate does |
| Create an x-section in a single sketch | As today: parent link by the sketch's own name (`hide`, `-<parent>` suffix). Works the same for a plan-only or a profile-only sketch |
| Companion drawn on by an older release | **Promote** it to a real sketch, but only if its `.tdr` actually has drawing items. An empty `.tdr`, written just by opening the view, doesn't count. Deleted-view companions (`~td:companion:del`) are never promoted |

### 3.5 The setting
- **Key:** `DISTOX_PLOT_DECOUPLED`, a boolean, default `FALSE`, at level `T`, in the `GEN` group. It goes in `TDPrefKey.mPlot`, right after `DISTOX_PLOT_CACHE`.
- **Checked in code as:** `TDLevel.overExpert && TDSetting.mPlotDecoupled`. It is checked **only in UI code** (dialogs, lists, menus, buttons). Data and drawing code never reads it.
- **Always, in both settings:**
  - `DrawingWindow` uses the slot model (§3.1): each slot is loaded on its own; an empty slot is null, its pid is -1, and its names are null.
  - Each loaded slot is calculated from its own start station (except existing pairs with different starts, §3.2 rule 4).
  - During a data download the loaded slots update live; other sketches are recalculated when opened.
  - Pair operations are built from single-sketch `DataHelper` calls.
- **Off (today's UI):**
  - Sketches are listed as pairs; creating a sketch creates a pair; rename, delete and undelete act on the pair.
  - The plan/profile switch is shown. It is the off-mode UI's only notion of a partner: it calls `loadSlot(otherType, pid of the same-base-name sketch)` and shows that slot (decision A, 2026-12-15: load on switch). Switching is no longer instant, but the sketch cache (`mPlotCache`, on by default) keeps it fast.
  - Because slots are independent, keeping the other slot loaded for an instant switch (option B) is a small later change if users or the maintainer ask for it.
  - A companion opens as an ordinary empty sketch. Drawing on it promotes it to a real sketch (the same rule as for companions an older release drew on).
- **Mission C (tabs)** uses the same `loadSlot` to put any plan and any profile in the two slots independently.
- **On (new UI):** every real row is a separate sketch, companions are hidden, the plan/profile switch is hidden, and create, rename, delete, undelete and Split act on one sketch.

---

## 4. Fixes and changes needed

### 4.1 Existing bugs (fixed first, as separate PRs)
1. `insert2dPlot` is not a transaction, and it returns the plan id even if the profile insert failed. Also remove `ShotWindow.makeNewPlot`'s `mPIDp + 1L`.
2. Name checks: `ShotWindow.hasSurveyPlot` checks only `name+"p"`, and `DrawingWindow.hasSurveyPlot` checks **stations** (`hasSurveyStation`) instead of plots.
3. `ShotWindow.startExistingPlot` (null `plot2`) and `DrawingWindow.switchNameAndType` (null `p1`) crash with an NPE.
4. `renamePlot` doesn't update the x-section parent links (`hide`, `-<parent>` suffix), and doesn't clear the sketch cache. A new sketch with the old name then shows stale drawings.
5. The cSurvey export loses the profile when there is no plan (`TDExporter` ~662). The `DrawingWindow` CSX export menu silently exports nothing when there is no plan.
6. PDF export crashes on an empty sketch (`DrawingCommandManager.getBitmapBounds`).
7. `PlotReloadWindow`, opened from an x-section, clears and overwrites the live x-section manager.
8. `mPid1`/`mPid2` default to 0, so the `>= 0` checks never detect a missing view.

### 4.2 Drawing classes (maintainer step 1)
- Add helpers in `DrawingWindow`: `hasPlan()`, `hasProfile()`, `originPlot()`. `originPlot()` returns `mPlot1` when it exists, so today's behaviour doesn't change.
- Add null checks with `TDLog.e` at every unguarded use found in the review: `loadFiles`, `doMoveTo`, `setBarriersAndHiddens`, `renamePlot`, `setPlotOrigin`, `getOrigin`, `duplicatePlot`, `makeNewPlot`, `doComputeReferences`, `incrementalUpdateDisplay`, `recomputeReferences`, `recomputeProfileReference`, `doUriExport`, `doSplitPlot`, the INFO menu, and the EXPORT menu (which shows `"survey-null"`).
- **`DrawingSurface`:** make every method that uses both managers null-safe. Reset the manager of a view that isn't loaded to null, so a stale manager from another sketch is never used.
- **`SavePlotFileTask`:** the cSurvey auto-export uses `getOrigin()` and assumes both views exist.

### 4.3 Exporters (maintainer step 2)
- **cSurvey** (`TDExporter.exportSurveyAsCsx`, `DrawingWindow.exportAsCsx`): write an empty `<plan>` or `<profile>` block for a missing view, and take the branch and file name from whichever view exists. For a linked pair in the new mode, read the partner's drawing from its file.
- **Therion** (`TDExporter.doTherionMaps`), **Overview** and **ScrapOutline**: skip companions.
- **SVG, DXF and XVI:** use a sensible bounding box when the sketch is empty (today the SVG is 0x0).

### 4.4 Consecutive ids (maintainer step 3)
- `DataHelper.undeletePlot`: find the partner by name instead of `pid+1`.
- `UndeleteDialog`: group deleted plots by base name and accept single rows.
- `PlotListDialog`: build the list from both row types and map each entry to its row. Today it parses the translated label text.

### 4.5 Database methods (maintainer step 5)
- `PlotInfo.isCompanion()`
- `isNameFree(sid, base)`
- `insertSketch(sid, base, type, start, azimuth, oblique)`, which inserts the real row and its companion
- `selectSketch(sid, name | pid)`, `selectSketches(sid, status, withCompanions)`
- `deleteSketch`, `undeleteSketch`, `renameSketch`, `splitSketch`, `promoteCompanion`
- Rewrite the existing pair methods (`insert2dPlot`, the paired `getPlotInfo` calls) on top of these, without changing their behaviour.

### 4.6 Setting
- `TDPrefKey.mPlot`: the new row.
- `TDSetting`: the field, loading (`++k` order), `updatePrefPlot`, and an `importSettings` case.
- `res/values/strings.xml`: title and summary next to `pref_plot_cache_*`.
- Every `int18/values-XX`: a `<!-- TODO string ... -->` marker in the same position. `fa`, `ir` and `sl` don't have the neighbouring strings, so place the marker next to the nearest existing ones.
- Optional docs: `AIhelp/ai/settings.txt`, `assets/man/page_settings.htm`.

### 4.7 User interface in the new mode
- `PlotNewDialog`: Plan / Profile (Extended or Projected) / Plan + Profile, with one name field checked against all sketches. The choice is passed through the `INewPlot` interface to its users (`ShotWindow`, `DrawingWindow`).
- `ShotWindow.startDrawingWindow` / `startExistingPlot`: open one sketch.
- Lists (`PlotListDialog`, `ScrapOutlineDialog`, `UndeleteDialog`) and the recent plot: hide companions, and mark linked pairs.
- `PlotRenameDialog`: rename, delete and Split for single sketches.

---

## 5. Steps: small PRs, all in one release

| PR | Content | Depends on |
|---|---|---|
| 1a–1h | Existing bug fixes from §4.1, one PR each | – |
| 2 | Drawing classes handle a missing view, plus helpers and `DrawingSurface` safety (§4.2). No visible change | 1 |
| 3 | Exporters (§4.3). No visible change for existing pairs | 2 |
| 4 | Remove the consecutive-id assumption from reading (§4.4) | 1 |
| 5 | Database sketch methods and companion support (§4.5). The existing pair methods are rewritten on top of them | 4 |
| 6a | One `TDNum` per slot (`numFor(slot)`), still calculated from the plan's start for both, through the shared `TDNum` cache (start station + data version). No visible change, no extra calculation | 2 |
| 6b | Slot model: `loadSlot(type, pid)`, empty slots (including both empty), each slot from its own start station (§3.2 rule 4 exceptions). No visible change for existing pairs | 6a, 5 |
| 6c | Off-mode switch loads the same-named sketch into the other slot; companions promote on drawing. **Visible change for all users: the switch reloads** | 6b |
| 7 | Setting, strings and translation markers (§4.6) | – |
| 8 | New UI (setting on): `PlotNewDialog`/`INewPlot`, lists, rename, delete, undelete, Split, duplicate, Overview (§4.7) | 6c, 7 |
| 9 | Compatibility test archives and manual test notes for the maintainer | all |

- Each PR builds with **Gradle** (`./gradlew assembleDebug`) and with **Ant** (`ant -f build-noai.xml debug`).
- PRs 1–5 change no visible behaviour, which makes them easier to review and safe to merge early.
- PR 6 (a–c) is the main refactor and runs for **every** user. It must keep today's UI working with existing pairs. It is split so that 6a and 6b change nothing visible.
- The setting comes after the database work, unlike the maintainer's suggested order (setting before DB methods). Say so in the first PR description.
- Only the new UI is behind the TESTER-level setting; the new code is not.
- The release ships only after PR 9 passes. **No database version change in this release** (to be agreed with the maintainer).

---

### 4.8 Checks done (2026-12-15)
- **Older releases with a missing `.tdr` (companions): safe.**
  - `DrawingWindow.loadFiles` / `DrawingSurface.modeloadDataStream` check that the file exists; a missing file only logs `"load files failure"` (and only when both are missing).
  - Therion export (`TDExporter.doTherionMaps`) writes `input` and `map` only when the `.tdr` exists.
  - `Archiver` adds plot files with `addOptionalEntry` ("plot file CAN be missing").
  - Overview logs `"Overview load failure"` and continues.
  - So older releases already handle a view that was never opened; companions are the same case.
- **Cave3D (`TopoGL`, `c3in`, `c3out`, `c3db`) and `tdm`: not affected.** They don't read the `plots` table or `.tdr` files (3D sketch code is commented out, `NO_C3D`).
- **Not in the plan before, now covered:** survey rename, survey split, station remap and `Archiver` move or rewrite plot files by plot name, so they must handle the `.del.tdr` file (§3.4). `SurveyWindow.remapStationNames` also iterates plan and profile names to rewrite x-section links in `.tdr` files; it already tolerates a missing file per name (to be verified in PR 5).

## 6. Testing
The repo has no automated tests, so testing is manual, on a device, with prepared survey archives.

### 6.1 Sample archives made by the **current (older) release**
These test R3, the riskiest requirement now that everyone runs the new code.
1. Normal pairs, with drawings in both views.
2. A pair where one view was never opened (no `.tdr`).
3. Deleted pairs, and an undeleted pair.
4. Pairs with private and shared x-sections, photos and audio.
5. A survey after a survey split (`transferPlots`) and after renames.
6. If one can be made: a pair whose two rows have different start stations.

### 6.1b Sample archives (created with the new mode)
1. A plan only.
2. A profile only, both extended and projected.
3. An existing pair, created with the setting off.
4. A linked pair after Split.
5. A deleted single sketch, and a deleted sketch from a linked pair (its `.del.tdr` must not show in an older release, and must survive an archive round trip in both releases).
6. A sketch with private x-sections (shared x-sections off), photos and audio.
7. A renamed sketch.

### 6.2 Test matrix
| Check | Current release (no feature) | New release, setting off | New release, setting on |
|---|---|---|---|
| Archive imports | ✔ must work | ✔ | ✔ |
| Open every sketch, without crashes | ✔ (companions are empty views) | ✔ | ✔ (companions hidden) |
| Rename, delete, undelete | ✔ (acts on the pair) | ✔ | ✔ (per sketch, Split) |
| Therion survey export | ✔ | ✔ same output as before for existing pairs | ✔ companions skipped |
| cSurvey, DXF, SVG, SHP, XVI, PDF | ✔ | ✔ same output as before for existing pairs | ✔ empty view where missing |
| Overview | ✔ | ✔ | ✔ |
| Live DB after installing an older release | ✔ must work | – | – |
| Promote a companion that an older release drew on | – | ✔ | ✔ |
| A deleted view of a linked pair stays hidden (older release shows an empty view; never promoted) | ✔ | ✔ | ✔ |
| Change the start station of one view of a linked pair: both rows updated | ✔ (consistent) | ✔ | ✔ |
| Existing archives from the older release (§6.1): every sketch opens identically, exports unchanged | – | ✔ | ✔ |
| Switch between sketches and surveys; no stale drawings | – | ✔ | ✔ |
| Plan/profile switch (reload) keeps zoom, offset and current station; no unsaved changes lost | – | ✔ | – |
| A plan and a profile with different start stations and different base names loaded together: positions, references, data download | – | – | ✔ |
| Data download while a sketch is open | – | ✔ | ✔ |
| **Timing** on a large survey (thousands of shots, loops): open a sketch, plan/profile switch, data download. Compare with the current release; no step may be noticeably slower except the first switch after opening | ✔ (baseline) | ✔ | ✔ |

---

## 7. Risks

| # | Risk | Likelihood / impact | Mitigation |
|---|---|---|---|
| 1 | **Stale static managers or cached sketches** when only one view is loaded: another sketch's drawing changes silently | Medium / **High** (data loss) | Reset the manager of a view that isn't loaded. Never use a manager for a view that isn't loaded. Clear the cache on rename and Split. Test switching between sketches and surveys |
| 2 | **One of ~90 unguarded uses is missed** → crash | High / Medium | Helpers instead of scattered checks. Log with `TDLog.e` so missed cases show up. Test every menu action with plan-only and profile-only sketches |
| 3 | **A pair ends up with mixed status or ids that aren't consecutive** → older releases break (undelete offers nothing, the wrong row is restored) | Low / **High** | Only `DataHelper` writes pairs, in transactions, and checks the ids after inserting |
| 4 | **A database version change for another reason in the same release** → older releases reject its archives | Low / High | Agree with the maintainer: no database version change in this release |
| 5 | **An older release writes or draws on a companion** | Medium / Low | Promote only when the `.tdr` has drawing items. An empty `.tdr` only adds an empty map to that release's Therion export |
| 6 | **Split moves a sketch to a new id** → broken photo, audio or x-section links | Medium / Medium | Update every link in the same transaction. Test with photos and private x-sections |
| 7 | **Survey split (`transferPlots`) keeps ids and moves rows by start station** | Low / Medium | Rule 4 keeps both rows of a pair together. Check id collisions as part of the bug fixes |
| 8 | **Older releases show the profile in the plan's orientation** | Certain / Cosmetic | Document it |
| 9 | **Checking companion `.tdr` contents slows the lists** | Low / Low | Check only companions that have a file, using file size first |
| 10 | **Upstream review load:** a large change to `DrawingWindow` | Medium / Medium | Small PRs, PR 6 split into 6a–6c with no visible change until 6c. The bug fixes are useful on their own. Note: only the new UI is behind the TESTER setting, the new code is not (risk 15) |
| 11 | **Setting order or translation mistakes** | Low / Low | Place the row right after `DISTOX_PLOT_CACHE`. Run `utils/strings_check.pl` |
| 12 | **The setting is checked with `overTester`**, so it never turns on | Low / Medium | Use `TDLevel.overExpert`, as `DISTOX_PLOT_SPLIT` does |
| 13 | **No automated tests** → regressions in existing pairs | Medium / High | Sample archives, comparing exports with the old output, and the test matrix |
| 14 | **Deleted names stay reserved**, so users can't reuse them | Certain / Low | This is today's behaviour. Explain it in the "name already used" message |
| 15 | **The new code runs for all users**, not only TESTER level, so a regression hits everyone | Medium / **High** | Small PRs, the "setting off" column of the test matrix comes first, compare exports of existing pairs with the old output |
| 16 | **The plan/profile switch reloads** instead of being instant; users or the maintainer may object | Medium / Low | Sketch cache keeps it fast. Slots are independent, so keeping the other slot loaded (option B) is a small later change |
| 17 | **Per-slot `TDNum`:** code that reads `mNum` for the wrong slot gives wrong station positions when plan and profile have different start stations | Medium / Medium | Replace `mNum` with `numFor(slot)` everywhere; test a plan and a profile with different start stations open together |
| 18 | **Plan-side references to the profile** (`recomputeProfileReference`, projected-profile azimuth) assume the profile is the plan's partner | Medium / Low | Take them from whichever profile is in the profile slot, or show none when the slot is empty |
| 19 | **A deleted view's drawing reappears** (older release loads it, or the promote rule restores it), or **is lost** (a file operation forgets the `.del.tdr` file) | Medium / Medium | Rename to `<survey>-<name>.del.tdr`; never promote `~td:companion:del`; one `TDPath` helper for the name, used by every file operation listed in §3.4. An older release archiving or renaming the survey drops or orphans it: accepted, it is deleted data |
| 20 | **Start stations of a linked pair diverge** → older releases show a shifted profile | Medium / Medium | Changing one view's start updates both rows; existing pairs with different starts use the plan's start |
| 21 | **Slower switching or data download** from extra survey calculations (`TDNum`, including loop closure) | Medium / Medium | Shared `TDNum` cache by start station + data version (§3.1); timing check in the test matrix |
| 22 | **Stale shared `TDNum`** after a data change that doesn't bump the data version → wrong station positions | Low / Medium | Bump the version in one place (`DataHelper` shot writes, data download, reduction settings); clear the cache when the survey changes |

---

## 8. Answers to the four questions

**1. Will it support all current features, including exports?**
Yes.
- **Setting off:** the UI is the same as today. The one visible difference: the plan/profile switch reloads the partner sketch instead of swapping instantly.
- **Setting on:** every feature works. The differences:
  - There is no plan/profile switch, because each sketch is separate (step C's tabs can bring quick switching back).
  - cSurvey export writes an empty block for a missing view. For a linked pair it reads the partner from its file, so nothing is lost. The expert-level "second view" export works the same way.
  - Therion export skips companions. The `.thconfig` file still lists both projections, which does no harm.
  - Overview, x-sections, duplicate, scrap split and merge, PDF, DXF, SVG, SHP and XVI exports, backups and recovery, and data download updates all keep working. During a data download, only the open sketch updates live; others are recalculated when opened.

**2. Will there be an on/off setting so the user can choose?**
Yes. It is a checkbox in the general SKETCH settings.
- Off by default; off is today's UI. The code underneath is the new single-sketch code in both cases.
- It can be switched at any time without converting data.
- It starts at TESTER level. Making it available to more users later is a one-line change.

**3. Can the new way open old data, and the old way open new data?**
Yes, in both directions, because the data on disk has the same format.
- **New way, old data:** existing pairs appear as two "linked" sketches. Split gives one of them its own name.
- **Old way, new data:** new sketches appear as normal pairs with one empty view. Drawing on the empty view promotes it to a real sketch.

**4. Can older releases (without this feature) open the new data?**
Yes, both archives and the live database.
- **How:** no database version change, no new column, and every sketch stored as a complete `p` + `s` pair with consecutive ids, the same status and the same start station. An older release sees a normal sketch with one empty view.
- **Conditions:**
  - the pair rules must hold;
  - no database version change for other reasons in this release.
- **Small differences in older releases:**
  - the profile is shown in the plan's orientation;
  - opening the empty view can create an empty drawing file, which appears as an empty map in that release's Therion export;
  - rename and delete act on both views together.

  None of these lose data.
