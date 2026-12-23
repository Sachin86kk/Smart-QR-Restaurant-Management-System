# TableFlow Java V2
Java 21 + Spring Boot 3.5 + PostgreSQL + Flyway + JDBC + HikariCP + ZXing. The original Python source remains in this branch for reference; Docker runs only Java. Main remains the live Python version. Existing web UI and REST contract retained, including exclusive table sessions, kitchen tickets, editable cart, stock, waiter requests and QR codes. Polling remains 2 seconds. Authentication is explicit server-side role and guest token checks using compatible PBKDF2 hashes, not Spring Security filters. Transactions serialize restaurant writes with a PostgreSQL advisory lock; inventory rows are locked and numeric quantities exact. This is a single restaurant design.

## Local
Install Java 21, Maven and PostgreSQL 16+ (or use compose.yaml). Set DB_PASSWORD, DB_USER (default tableflow), JDBC_DATABASE_URL (default jdbc:postgresql://localhost:5432/tableflow), ADMIN_PASSWORD, KITCHEN_PASSWORD, WAITER_PASSWORD (each at least 12 characters), then run mvn spring-boot:run. Set PUBLIC_BASE_URL for QR codes. Flyway builds schema on startup. Demo data is inserted once; use SEED_DEMO=false for migration. Never commit credentials.

## Migration
Do not point production traffic at an empty V2 database. Freeze V1 writes, create and verify a consistent SQLite backup, configure a fresh Postgres target, start V2 with SEED_DEMO=false to apply Flyway, stop V2, install psycopg[binary], set DATABASE_URL to target connection URI, and run python scripts/import_sqlite.py backup.db. The script refuses nonempty target, copies all records (including QR tokens, hashes, sessions, locks and inventory), resets sequences and validates counts transactionally. Compare totals, stock, sample QR/login and active locks before traffic cutover. Keep the original backup and V1 for rollback; reconcile new V2 writes before rolling back. Existing printed URLs require the same production domain or a redirect. No data has been copied just by creating this branch.

## Verification
mvn verify with isolated Postgres and environment passwords (see GitHub Actions). Tests exercise concurrent order ownership, idempotency, authorization, waiter completion and safe release. Do not run integration tests against production. Docker build compiles Java; live browser and migration reconciliation are separate gates. No paid plan upgrade is required by the source.

## Java V3 preview
Additive Flyway V2 migration; all V2 routes retained. Admin/waiter operations console at /v3.html?role=admin or waiter. Optional table activation permanently enables one-time-code mode on that table, and claims session at activation; non-activated tables retain V2 QR behavior. Upload actual dish photos, set preparation targets, spice notes, individual dish status, audible announcements (browser requires sound enabled), branch grouping and seat capacity. POS uses configurable tax, printable invoice and manually confirmed split cash/UPI/card payment ledger; not a certified GST invoice or gateway integration. Staff accounts retain old role login; branch records are organizational grouping, not tenant isolation. Loyalty earns points after paid bill; no redemption. Demand baseline is a 7-day average, not ML. Installable web app manifest and service worker, not native APK/IPA. Original Python SQLite import script is for V2; migrate to V2 before upgrading schema. Review costs, invoice compliance and access scope before production.

### V3.1 simplified POS
The operations link now opens a table-first POS, bill history and optional More settings. Waiter activation codes have been retired; QR scanning works without codes, and the first successful order claims the table. Existing dining locks and QR tokens are preserved. Old activation endpoint returns 410 and the versioned join endpoint still accepts joins without a code. Existing invoice settlement and staff authorization remain unchanged.

### V3.2 waiter add-on orders
Waiter queue lists active dining tables with Add item. Catalogue items use current server-side menu price and normal atomic recipe inventory deduction. Off-menu items can be priced immediately or saved as unpriced drafts, then confirmed later. Confirmation creates exactly one linked kitchen order in the same guest session. Pending drafts appear to staff and guest but are not billable; billing and release are blocked until they are priced or cancelled. Staff and guest display parent and sub-order IDs. Final invoice includes served extras and preserves existing payment rules. Off-menu ingredients/costs cannot be inferred and are not auto-deducted; custom costs remain unrecorded. Finalized invoices cannot be modified by waiter extras. No V1/V2 changes.

### V3.3 grouped order table
Order lists display one row per main order, a clickable count of placed sub-orders (or NA), and combined quantities and amounts excluding cancelled tickets. Opening details shows the original order plus all linked sub-orders with independent status controls. Pending-price drafts remain separate and are not counted as placed sub-orders. Kitchen preparation tickets and database/billing records are unchanged.

### V3.4 cancellation and kitchen queue
Customer can cancel their own Received tickets; kitchen and admin can cancel Received tickets, never after any item begins preparation. Transactional inventory restore is idempotent and records cancellation actor/reason/time. Cancelled tickets remain in history and do not contribute to invoices. Kitchen queue highlights oldest preparing ticket, or the next received ticket; upcoming orders and ready-for-pickup tickets stay visible. The queue advances as status changes; staff must explicitly start preparation. POS release is always visible, enabled only after all tickets are served/cancelled, requests and pending prices resolved and any served invoice paid. Admin uses the same strict endpoint; the original admin release API is retained for legacy compatibility. No QR or database records are removed by migration.

### V3.5 table release
All orders cancelled in a session automatically clear its table lock and pending service requests/drafts; original guest can read cancellation history for 12 hours but cannot place further orders. Admin generates the invoice after food is served, then can manually release without payment settlement. POS release button stays enabled; backend blocks active food or unresolved prices, generates the invoice automatically if necessary and retains unpaid balances. No 30-minute auto-release timer. Existing legacy release API remains compatible.

### V3.6 occupied-table release and POS override
Available tables hide Release Table. Admin release requires served orders and generated invoice. POS can explicitly override with a reason and confirmation for the current session; confirmed noncancelled items are invoiced, pending unpriced drafts cancelled, remaining tickets tagged Released table / Pickup, and the lock freed. Active pickup tickets do not block new dining sessions. Invoiced tickets cannot be cancelled under the original cancellation policy. Outstanding balances remain unpaid until actually collected. No timer.

### V3.7 integrated POS and daily receipts
Admin and waiter sidebar open POS inside their existing workspace, including bill history and More settings. Standalone /v3.html remains supported. Admin table invoice opens shared collect-payment dialog, supports split payments and refreshes after each receipt. Orders shows actual recorded receipts by payment timestamp in Asia/Kolkata, including older invoices paid today; unpaid invoice totals excluded. No payment gateway is implied.

### V3.8 date-wise orders
Admin Orders defaults to today (Asia/Kolkata), with date picker and previous/next day navigation. Orders are grouped by main order creation date, retaining all linked suborders even across midnight; receipts are counted independently by payment timestamp. /api/staff accepts optional date and returns order_day, preserving daily_payments for today. Kitchen queue and other admin views remain unchanged.

Admin Orders also supports combined date and grouped status filters (All, Received, Preparing, Ready, Served, Cancelled), live counts and Reset. Daily receipts remain the full selected day's payment total regardless of status filter.

### V3.9 compact kitchen queue
Three adjacent lanes (Upcoming, Preparing, Ready) with medium-sized tickets, per-lane counts, FIFO upcoming highlight, per-dish preparation controls, timers, notes, pickup labels and pre-preparation cancellation. Ready tickets remain visible until waiter serves. Narrow screens scroll horizontally; full-screen layout stays compact. No backend or database changes.

### V3.10 daily POS report and PDF export
Admin POS includes Daily report with date selection (IST), ticket and item history, main/sub-order IDs, cancellation details, invoices, historical outstanding balances, actual receipt transactions and method breakdown. All records for the selected day are included without the Bill History 100-row limit. Invoices generated/paid that day and all outstanding at cutoff are listed. Server-generated paginated PDFBox PDF downloads via authenticated endpoint; reports are admin-only. Order states reflect current records, not an immutable day-end status snapshot. PDF uses INR and standard Latin fonts; unsupported characters are replaced, while UI retains original text.

### V3.11 tabular PDF report
Landscape A4, compact summary metrics, repeated table headers, alternate row shading, wrapped cells, order/sub-order references, item-level details, invoice ledger and payment transaction tables. Long rows continue across pages without truncation. Existing reporting calculations and API retained.

### V3.12 configurable dining discounts
Admin Discounts manages percentage or fixed-amount offers, minimum subtotal, optional cap and activation. Guests select a single available offer before final billing; staff can select or remove it from POS. Terms are snapshotted on selection, existing selections honored after edits/deactivation. Eligibility and discount amount computed server-side on final noncancelled invoice subtotal, before configured tax. No stacking or retroactive changes to generated invoices. Daily report/PDF include discount amounts and name. Loyalty uses net subtotal. No default offers seeded.

Generate Bill in both admin and POS opens a single inline invoice preview with selected offer, effective savings, optional checkbox-enabled additional 0.01–99.99% discount on the post-offer pre-tax subtotal, and live total. Admin and waiter billing roles can authorize it. Transactional server validates the quote and snapshots the discount amounts, rate and staff role. Existing invoices cannot be edited; emergency POS release retains configured offer only.

### V3.13 settlement and vouchers
Full recorded payment auto-releases the same dining session atomically; partial payments do not. Zero-balance invoices release immediately. Old receipt is readable with the original guest token for 30 days after closure (legacy invoice date fallback); ordering access is revoked. Customer receives final breakdown and payment history. Optional unique case-insensitive voucher codes on offers are hidden from public lists, redeemed by code, and replace rather than stack with public offers; manual staff discount remains separate. Vouchers are reusable across dining sessions unless disabled, not single-use coupons.

### V3.14 checkout payment breakup
Review cart displays previous non-cancelled orders separately from new cart subtotal, session-wide selected offer or voucher savings, net subtotal, configured tax estimate and estimated final payable. Updates on quantity and offer changes, and refreshes quote on polling without replacing item instructions. No actual charge at checkout; unpriced extras excluded and staff discounts applied at final billing. Customer response exposes configured tax basis points. No database schema changes.
