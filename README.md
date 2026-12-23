# TableFlow — QR restaurant ordering

A warm cream / charcoal / orange themed, runnable full-stack MVP for a single restaurant. FastAPI, SQLite, vanilla JavaScript, responsive CSS, server-generated QR PNGs. Includes six sample tables and nine menu items with ingredient recipes. No paid API is needed.

## Run locally

Requires Python 3.10+.

```bash
python -m venv .venv
# Windows PowerShell: .venv\Scripts\Activate.ps1
# macOS/Linux: source .venv/bin/activate
pip install -r requirements.txt
python -m uvicorn app:app --host 0.0.0.0 --port 8000
```

On first startup, the application creates `data/restaurant.db` and prints randomly generated passwords for admin, kitchen, and waiter to the terminal. Save them securely. Alternatively set `ADMIN_PASSWORD`, `KITCHEN_PASSWORD` and `WAITER_PASSWORD` environment variables **before the first startup**. They are hashed in the database; changing environment variables after initialization does not change existing passwords.

Open `http://localhost:8000` for the staff workspace selection. Admin: `/admin`; kitchen: `/kitchen`; waiter: `/waiter`.

## Test with real phones

Connect the server computer, kitchen device and customer phone to the same Wi-Fi. Open the admin dashboard using the server's LAN IP (for example `http://192.168.1.10:8000/admin`, replace with your actual IP). Open **Tables & QR**, then **QR code**, and download or print each table card. Scan with the native phone camera. Do not print codes generated from `localhost` for use on other devices. Allow inbound port 8000 in the local firewall if required. For internet deployment, configure `PUBLIC_BASE_URL` to the stable HTTPS public origin before printing the codes. No standalone scanner app is required.

## Workflow

1. Admin generates a unique random QR token for each table; labels are unique. A QR opens the customer menu for that table. It can be disabled or rotated (old link becomes invalid).
2. Guest adds dishes, quantities, item-specific instructions and an order note. Server validates prices, inventory and table identity, and allocates an increasing order ID. A retry with the same request ID does not create another order.
3. Kitchen sees tickets oldest-first in each queue column, with table number, ticket ID, item quantities, notes, time, and amount. Kitchen marks Received -> Preparing -> Ready.
4. Waiter sees Ready tickets and marks Served; customer tracks status in My orders. Staff dashboards poll every two seconds; optional sound is enabled by a staff button. A network interruption can delay updates.
5. Guest can call a waiter, request water or ask for the bill. Staff acknowledges and marks the request done. Duplicate open calls of the same type for one table are coalesced.
6. Admin controls menus and recipes, stock units and thresholds, positive/negative stock adjustments, and stock logs. An order deducts all recipe ingredients atomically. A dish with inadequate ingredients is not orderable. Admin may cancel Received orders and restore stock; once preparing, stock is not automatically restored to avoid incorrectly counting consumed ingredients.

## Deployment

A Dockerfile is included. Use a single service replica with persistent volume mounted at `/data`, set `DB_PATH=/data/restaurant.db`, `PUBLIC_BASE_URL` and staff password variables. Configure HTTPS at your host, back up the database, and do not expose port 8000 directly to the public internet without TLS. For multiple replicas, migrate to PostgreSQL and a shared event system. Railway deployment uses the Dockerfile and a persistent volume.

## Scope / production hardening

This MVP uses 2-second polling rather than WebSockets, a sample menu with food icons rather than uploaded photographs, shared per-role credentials rather than individual staff accounts, and a 12-hour guest session. Table occupancy in admin is inferred from active orders, not physical presence. Anyone holding an active QR URL can open that table remotely; use staff-activated dining sessions and presence controls before production use. Guest order history is scoped to its browser session, not all diners at a table. Add login rate limiting, staff account management/password resets, secure cookie-based sessions, audit and retention policy, monitoring, backups, GST/invoicing and payment integration as needed. No online payment or GST calculation is implemented. The displayed order value is not confirmed revenue. No external SMS/WhatsApp/push notifications; the waiter dashboard receives requests while open. All seed prices, recipes and stock quantities are examples and must be replaced for real restaurant operations.

## Verification performed

Backend integration tests passed for distinct table QRs, valid QR PNG generation, sequential tickets, order retry idempotency, guest isolation, quantity and note preservation, inventory deductions, cancellation restoration, role permissions, order transitions, waiter call transitions, QR rotation, menu creation, and insufficient stock rejection. JavaScript syntax check passed. Interactive Chromium browser verification was blocked by the environment's browser policy; visual layout and full browser interaction remain to be verified on a real device.

## TableFlow 2.2 — exclusive table sessions
The first successful order claims a table for its browser's secret guest token, transactionally with the order and inventory update. All guest endpoints and QR joins enforce the lock; other browsers receive HTTP 423. Scanning alone does not reserve a table. Owner may order again and track or call staff until admin releases after orders and service requests finish. Release revokes all previous guest tokens without changing the printed QR. Existing active orders are backfilled once, choosing the earliest active order per table. Existing completed order history is retained. A static QR cannot prove physical presence; someone holding an available table's link may still claim it first. This is session-based exclusivity, not hardware identification.
