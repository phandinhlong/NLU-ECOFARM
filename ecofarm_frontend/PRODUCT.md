# Product

<!-- impeccable:product-schema 1 -->

## Platform

web

## Users

Five roles share one application, each seeing only their own work:

- **ENGINEER (Kỹ sư nông học)** — the daily operator. Creates batches, records cultivation events, reviews and corrects them, runs QC, harvests, activates a batch for sale. Works on a laptop in the greenhouse office and on a phone in the greenhouse aisles.
- **ADMIN (Quản trị viên)** — approves QC that the system flags, manages catalog (greenhouses, varieties, certificates), sees the overview dashboard, oversees anchor status.
- **FARMER (Công nhân)** — narrow, phone-first surface: my batches, my greenhouse, my assigned work, write cultivation log entries.
- **PACKER** — activation and label printing only.
- **QUALITY_CONTROL** — QC and harvest only.
- **Consumers (unauthenticated)** — scan a QR sticker on a melon and land on the public trace page.

## Product Purpose

Manage a high-tech melon farm end to end — greenhouse, variety, batch, cultivation log, QC, harvest, packaging — and turn that record into a tamper-evident provenance story: every batch is locked, hashed into a Merkle tree, anchored on a private Besu chain, and published to consumers through a signed QR label. Success is a batch whose record is complete, reviewable, and verifiable without anyone re-reading a paper log.

## Positioning

The record is the product. Most farm tools stop at data entry; here every logged event is approved, hashed, and anchored, and the same record is shown back to the consumer with its Merkle proof. The UI therefore has to make chain state and review state legible to non-technical farm staff.

## Operating Context

- Vietnamese-language interface, Vietnamese date and number formatting, metric units (°Bx, kg/quả, m², mS/cm).
- Used in bright greenhouse daylight on phones (390×844), on tablets in the packhouse (768×1024), and on office laptops (1440×900).
- Batch lifecycle states: DRAFT → GROWING → POLLINATING → NETTING → QC_PASSED → HARVESTED → ANCHORING → ACTIVE, plus ANCHOR_FAILED and RECALLED. Locking is irreversible and blocks all further log edits.
- Review workflow: an event is UNREVIEWED, APPROVED, or REJECTED; engineers may amend an approved event, which supersedes it.
- QC rules: 5 samples, Brix 13.0–15.0 °Bx, weight 1.2–1.8 kg, quarantine ≥ 15 days; QC can land in PENDING_REVIEW and needs an ADMIN decision.
- Labels print at 50 × 30 mm on a Zebra ZD230, one sticker per fruit, and the print stylesheet must stay intact.

## Capabilities and Constraints

- Vue 3 + TypeScript, Vue Router, Pinia, Vue Query, Axios services; Bootstrap 5 with bootstrap-vue-next; FontAwesome.
- Existing API contracts must not change; no mock data, no dummy pages, no hardcoded records to make screenshots look good.
- Every route, role rule, validation, and business flow that works today must keep working.
- `prefers-color-scheme: dark` currently re-tints a few variables; the product is designed and reviewed in light mode.
- Print CSS for the 50 × 30 mm sticker is a hard constraint.

## Brand Commitments

Name: NLU-ECOFARM (Melon Trace). Vietnamese copy throughout. Botanical green is the recognition colour; melon-orange is available as a secondary accent but must stay subordinate. No existing logo file — the leaf mark is drawn inline.

## Evidence on Hand

Real backend at `/ecofarm_backend-1.0-SNAPSHOT` with seeded greenhouses, varieties, certificates, batches, events, QC records and a running 4-validator Besu chain. Screenshots of the current build live in `artifacts/screenshots/`. No customer testimonials, pricing, or marketing claims exist and none may be invented.

## Product Principles

1. **The next action is always obvious.** Every screen answers: where am I, what matters, what do I do, what state is this in.
2. **State is the interface.** Batch, review, QC and chain state must be readable at a glance, without opening a detail panel.
3. **Density with air.** Farm staff scan lists; the screen must show enough rows to work with and still breathe.
4. **Nothing irreversible is accidental.** Locking a batch, deleting a record, rejecting an event all need a clear, calm confirmation.
5. **Same record, two audiences.** Staff and consumers see the same truth at different depths.

## Accessibility & Inclusion

Keyboard reachable navigation and modals, visible focus rings, labelled form controls, status conveyed by text as well as colour, touch targets ≥ 44 px on the phone layouts. No formal standard was mandated; WCAG 2.1 AA is the working target for contrast.
