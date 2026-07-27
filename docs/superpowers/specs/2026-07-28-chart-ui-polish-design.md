# Chart Creator, Dashboard, Detail UI Polish — Design Spec

**Date:** 2026-07-28  
**Branch:** `feat/chart-filters`  
**Status:** Draft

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

- Tonal selected container
- Border emphasis
- Optional check icon
- Stronger text weight on selected label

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

#### Validation clarity

- Keep existing path-based validation.
- Errors render inline at the specific rule/group location.
- Disable preview/save while invalid, with visible cause near problematic node.

---

### 3) Dashboard (`PrismDashboardScreen`)

- Chart cards receive stronger selected/focused state treatment.
- Consistent card shell across loading/empty/content states.
- Tap targets and spacing adjusted to match Creator visual system.

---

### 4) Detail (`PrismChartDetailScreen`)

- Selected datapoint summary card gets stronger visual anchor.
- Selected interaction style aligns with Creator/Dashboard selected token set.
- Drilldown CTA remains unchanged semantically; only visual hierarchy is improved.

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

Do not expand beyond UI behavior and existing flow invariants.

---

## Implementation Notes

- Keep edits scoped to `:ui` module unless small supporting adjustments are required.
- Reuse existing theme tokens and Material3 components where possible.
- Avoid introducing parallel style systems.

