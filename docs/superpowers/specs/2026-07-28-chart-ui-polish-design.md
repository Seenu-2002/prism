# Chart Creator, Dashboard, Detail UI Polish — Design Spec

**Date:** 2026-07-28  
**Branch:** `feat/chart-filters`  
**Status:** Reviewed

---

## Problem

The current Prism UI feels developer-oriented in key flows:

1. Selected states for table, x-axis, and y-axis are not visually obvious.
2. Chart creator layout lacks product-level visual hierarchy.
3. Filter builder interactions are functionally capable but not intuitive.
4. Selection affordances should be consistent across Creator, Dashboard, and Detail.

---

## Goals

- Make selected state obvious and consistent across Creator, Dashboard, and Detail.
- Improve creator screen aesthetics with clearer hierarchy and spacing.
- Introduce a guided, intuitive filter builder experience for all chart types.
- Preserve existing filter semantics and existing architecture boundaries.

## Non-Goals

- No changes to filter query semantics or core model behavior.
- No new chart types.
- No navigation architecture rewrite.
- No backend/serialization format changes beyond already-approved filter work.

---

## Approach (Selected)

Use a **structured UI redesign** with progressive disclosure:

- Keep existing screen responsibilities.
- Recompose layout into clearer visual sections and cards.
- Standardize selected-state tokens (shape, color, stroke, icon, typography).
- Keep all filter logic/validation in current `:ui` + `:core` pathways; redesign interaction model only.

---

## Screen Design

### Shared UI Unit Boundaries (Ownership)

To prevent inconsistent implementations across screens, this redesign introduces shared visual units inside `:ui`:

1. **SelectionVisualSpec** (constants/config object)
   - Owns selected-state token contract: container tint, border stroke, corner shape, check-icon usage, selected text weight.
   - Used by Creator, Dashboard, and Detail sections where selection is shown.

2. **SelectableCardSurface** (reusable composable wrapper)
   - Applies consistent selected/unselected visuals and interaction feedback.
   - Consumed by table cards, dashboard chart cards, and selectable summary blocks in detail.
   - Interface contract:
     - Required params: `selected: Boolean`, `onClick: (() -> Unit)?`, `modifier`, `content`.
     - Behavior: when `onClick != null`, role is selectable and selected semantics are exposed.
     - Icon policy: shows leading check icon only for selectable controls (`onClick != null`).
     - Non-clickable usage (detail summary) reuses color/border/typography tokens without selectable semantics.

3. **FilterGroupHeaderRow** (reusable composable)
   - Owns “Match ALL/ANY” label presentation + actions row style.
   - Used by all filter groups to keep nested tree UI consistent.
   - Interface contract:
     - Required params: `operator`, `isRoot`, `onOperatorChange`, `onAddCondition`, `onAddGroup`, `onRemove`.
     - Behavior: root remove performs full draft clear; non-root remove deletes that group node.

No changes to modules outside `:ui`; no additional responsibilities added to `:core` or `:db-room`.

### 1) Creator (`PrismChartCreatorScreen`)

#### Visual structure

Creator becomes sectioned into:

1. **Basics**: title + table selection
2. **Axes & Aggregation**: x-axis, y-axis, chart type, aggregation
3. **Filters**: guided builder (always visible section)
4. **Preview**: chart/table preview
5. **Actions**: save/cancel

Each section uses card containers and consistent vertical rhythm.

#### Selected-state language

Apply one selection system for selectable controls:

- Selected container uses a primary-tonal background
- Selected container has a visible border (1dp minimum)
- Selected clickable item shows a leading check icon
- Selected label uses semibold typography
- Unselected items keep neutral surface + normal weight

No state should rely only on font weight.

#### Axis/table selection UX

- Table rows become selectable cards with explicit selected treatment.
- X/Y selectors use clear selectable chips/cards with active/inactive contrast.
- Selected values are echoed in compact summary rows below selectors.

---

### 2) Filters UX (Creator, all chart types)

#### Visibility

- “Filters” section is always visible in creator.
- If table is not selected: show informative placeholder card.
- If table selected: show full guided filter builder.

#### Guided interaction model

- Primary actions:
  - `+ Add Condition`
  - `+ Add Group`
- Group headers use readable operators:
  - `Match ALL (AND)`
  - `Match ANY (OR)`
- Nested groups render inside indented cards with clear boundaries.
- Node-level actions: add condition, add group, remove.
- Root-level remove action resets draft to no filters (`null`), matching current state model.
- Empty root group collapses to `null`; empty nested groups remain invalid and render inline error.
- Nesting depth behavior:
  - Supports arbitrary depth in state/model,
  - Visual indentation increases only up to depth 3,
  - Depth > 3 reuses depth-3 indentation and adds a compact “Nested group” label to preserve readability on small screens.

#### Validation clarity

- Keep existing path-based validation.
- Errors render inline at the specific rule/group location.
- Disable preview/save while invalid, with visible cause near problematic node.

---

### 3) Dashboard (`PrismDashboardScreen`)

- Chart cards use `SelectableCardSurface` for selected treatment.
- Selected card acceptance criteria:
  - check icon visible,
  - selected tonal container applied,
  - selected border visible,
  - title and key value use selected emphasis typography.
- Loading/empty/content states use the same outer spacing and section title rhythm.
- Tap targets keep 48dp minimum touch area.

---

### 4) Detail (`PrismChartDetailScreen`)

- Selected datapoint summary uses `SelectableCardSurface` semantics (even if non-clickable in that context) for consistency.
- Acceptance criteria:
  - selected point summary appears in a visually distinct card shell,
  - non-clickable summary does not show check icon (icon reserved for selectable controls),
  - top line shows x-axis label/value pair with stronger typography than metadata lines,
  - drilldown CTA remains primary action and visually separated from metadata list.
- Drilldown CTA semantics stay unchanged; only spacing/typography/hierarchy are updated.

---

## Data Flow & Behavior Safety

- UI polish does not alter canonical filter generation (`filterExpression`) or compatibility mirroring rules.
- Existing query composition behavior remains intact.
- All redesign changes are presentational and interaction-flow improvements in `:ui`.

---

## Error Handling

- Keep explicit error rendering; no silent fallback.
- Stale/missing columns in filter rules show actionable inline errors.
- Placeholder states explain prerequisite actions (e.g., select table first).

---

## Testing Plan

Add/update targeted `:ui` tests for:

1. Creator selected-state rendering for table/x/y/chart type/aggregation.
2. Filters section visibility and placeholder behavior.
3. Guided filter builder interaction affordances and nested group presentation.
4. Dashboard/Detail selected-state visual behavior contracts.
5. Existing save/preview disabled behavior under invalid filter states.
6. Shared selected-state contract assertions for `SelectableCardSurface` usage points (creator table cards, dashboard cards, detail summary).
7. Accessibility criteria:
   - selectable controls expose selected semantics,
   - filter/group action controls have explicit content descriptions,
   - selected/unselected contrast meets Material3 accessible contrast guidance,
   - screen-reader labels for x/y/table selected summaries are explicit and stable.

Do not expand beyond UI behavior and existing flow invariants.

---

## Implementation Notes

- Keep edits scoped to `:ui` module unless small supporting adjustments are required.
- Reuse existing theme tokens and Material3 components where possible.
- Avoid introducing parallel style systems.
