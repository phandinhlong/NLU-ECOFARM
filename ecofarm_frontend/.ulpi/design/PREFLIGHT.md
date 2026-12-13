# Design Pre-Flight Checklist

> **Rule**: If a single box cannot be honestly ticked, the spec is not done. No implementation starts until all pass.

## 1. Identity Locked
- [x] Single distinctive aesthetic declared (navy/teal agricultural SPA, BioFrame shell)
- [x] Counterfactual default test passed: this look would NOT be produced for a generic admin panel
- [x] AI-slop banned by name (no default gray, no magic numbers, no arbitrary radius, no color-only status)

## 2. Design Language Complete
- [x] Color palette: app bg, surface, border, text scale, brand (navy/teal), semantic 4×4 (danger/warning/success/info)
- [x] Typography: font stack (Inter + JetBrains Mono), type scale (6 steps), line-height, letter-spacing rules
- [x] Spacing: 4px base scale (8 steps), applied to all padding/margin/gap
- [x] Radii: 5-step system (sm→full), component mapping defined
- [x] Shadows: 3-step elevation, component mapping defined
- [x] Layout tokens: header height, sidebar width, max content width, z-index layers (7 layers)
- [x] Transitions: fast/base, easing defined
- [x] Breakpoints: 768 / 1200, behavior per component specified

## 3. Component Coverage Complete
- [x] Every component in FEATURE_SPEC has a brief in DESIGN.md §5
- [x] States defined: default, hover, focus, active, disabled, loading, error
- [x] Responsive behavior per breakpoint per component
- [x] Accessibility: focus-visible, ARIA, touch targets, reduced motion
- [x] No component left "to be designed later"

## 4. Screen Coverage Complete
- [x] All target screens listed in FEATURE_SPEC §2
- [x] User flows documented with states (§3)
- [x] Edge cases: empty, loading, error, permission-denied, mobile overflow
- [x] Modal/Toast system covers all feedback needs

## 5. Token-to-Code Mapping Verified
- [x] Every DESIGN.md token maps to a CSS variable in `src/styles/index.css` (or documented as new)
- [x] Breaking changes noted (base font-size 14px, primary action teal)
- [x] No orphan tokens (defined but unused, or used but undefined)
- [x] Print CSS tokens protected

## 6. Accessibility Baseline
- [x] WCAG AA contrast verified for all text/background pairs
- [x] Focus ring design meets 3:1 non-text contrast
- [x] Color never sole indicator (badge + text always)
- [x] Skip link, focus order, ARIA roles specified
- [x] Reduced motion media query defined

## 7. Anti-Slop Gates
- [x] No default grays (#666, #999, #ccc, #eee) in spec
- [x] No magic numbers in spec (all via tokens)
- [x] No arbitrary border-radius (all via scale)
- [x] No box-shadow outside scale
- [x] No `!important` in component CSS (utility only)
- [x] No hardcoded Vietnamese in templates (all via STATUS_META/*_LABELS)
- [x] No enum raw in UI
- [x] Single light theme locked

## 8. Handoff Readiness
- [x] FEATURE_SPEC.md: screens, flows, components, responsive, a11y, acceptance criteria
- [x] DESIGN.md: locked design language, tokens, component briefs, mapping table
- [x] BUILD_HANDOFF.md: implementation sequence, file targets, verification commands
- [x] Plan updated with phase gates

## 9. Sign-off

| Role | Name | Date | Status |
|---|---|---|---|
| BA (Business Analyst) | — | — | ⬜ Pending |
| Design Lead | — | — | ⬜ Pending |
| Tech Lead | — | — | ⬜ Pending |

> **Do not start implementation until all three sign off.**