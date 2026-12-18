# LocalWarehouse

LocalWarehouse is a Spring Boot inventory and store-to-store surplus marketplace. Every store owner has a separate account and private inventory, invoices, and ledger. A single administrator can review data across stores.

## Features

- Session-based sign-in and store-owner registration
- BCrypt password hashing and server-side authorization
- Store-scoped inventory enforced by the service layer
- Dedicated admin sign-in and live, role-protected platform dashboard with owner/store access controls
- Add, edit and delete inventory items
- Increment/decrement stock with a non-negative quantity check
- Unique per-product QR codes with print/download support and a bundled ZXing camera/manual QR scanner
- Optional unique barcode registration and owner-scoped barcode lookup/stock adjustment
- Search, per-item low-stock limits and in-app alerts, stock totals and estimated inventory value
- CSV export of the currently displayed inventory
- Store city collected at registration; no postal code, GPS, or hard-coded store locations
- Surplus marketplace listings visible only to other stores in the same city
- Dedicated My Extra Stock workspace to review listings and close/reopen selling
- Purchase requests reserve listed stock; the seller confirms or rejects each request
- Seller confirmation reduces physical stock and creates a numbered invoice
- Cash, UPI transfer, and bank transfer payment records; seller verification updates both store ledgers
- Separate Orders, Billing, and Ledger pages
- Order history, invoices, payment references, and financial records scoped to participating stores
- Persistent MySQL storage
- Customer accounts can browse same-city available products and request unavailable products without changing stock
- Store owners can review and manage customer reservation records and customer product requests
- Batch-level manufacturing/expiry tracking, FIFO batch consumption, and expiry reports; expired quantities cannot be reserved or sold
- The inventory table shows batch numbers and expiry dates; adding to tracked stock records new batch details, while stock reductions consume the earliest-expiring eligible batch
- Read-only stock history records quantity changes with the actor, time, and reason
- Manual stock increases are recorded as purchases and decreases as sales
- Owner-scoped demand estimates for the next 7 and 30 days when at least three distinct recent sales days are available
- Inventory assistant with database-grounded fallback answers; optional external AI provider configured by environment variables
- Per-product inventory visualizations using responsive bar and pie charts
- Customer recommendations based on categories in completed reservations
- Responsive LocalWarehouse navy/teal theme and mobile bottom navigation

## Requirements

- Java 17 or newer
- Maven 3.8 or newer
- MySQL 8 or newer

## Configure and run (PowerShell)

Create a MySQL database or allow the configured MySQL user to create it. The default JDBC URL targets `localhost:3306/srm`; override it with `DB_URL` if needed. The local defaults are `root` / `root`; override them with `DB_USERNAME` and `DB_PASSWORD`.

Set credentials in the same PowerShell terminal used to start the application. Administrator credentials are read from environment variables:

```powershell
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "your-mysql-password"
$env:ADMIN_EMAIL = "admin@localwarehouse.com"
$env:ADMIN_PASSWORD = "choose-a-unique-password-at-least-12-characters"
$env:REMEMBER_ME_KEY = "set-a-long-random-secret-for-production"
# Optional password-reset email settings:
# $env:MAIL_HOST = "smtp.gmail.com"
# $env:MAIL_PORT = "587"
# $env:MAIL_USERNAME = "your-smtp-account"
# $env:MAIL_PASSWORD = "your-smtp-app-password"
# $env:MAIL_FROM = "LocalWarehouse <no-reply@example.com>"
# $env:APP_BASE_URL = "http://localhost:8080"
# Optional OpenAI-compatible chat-completions integration:
# $env:AI_API_URL = "https://provider.example/v1/chat/completions"
# $env:AI_API_KEY = "your-provider-api-key"
# $env:AI_MODEL = "provider-model-name"
mvn spring-boot:run
```

The admin account is created on first startup when both `ADMIN_EMAIL` and `ADMIN_PASSWORD` are set. Only one admin is supported; keep the same admin email on later startups. Sign in at `/admin/login`; there is no public admin registration. Store owners keep using `/login` and `/register`. Passwords are BCrypt-hashed and must be 12-72 characters. Set `REMEMBER_ME_KEY` to a private random secret in production. Store city is used to scope marketplace listings; exact distances and postal codes are not collected.

Forgot-password links are available from the store/customer and administrator sign-in pages. Configure the optional SMTP variables above to send reset links. Reset links expire after 30 minutes and can only be used once. Keep SMTP credentials in environment variables; never commit them.

Open `http://localhost:8080`. Administrator sign-in is at `http://localhost:8080/admin/login`. Camera scanning requires a camera permission and a secure context (`localhost` or HTTPS). If MySQL reports an access or connection error, check that its service is running and that `DB_USERNAME` and `DB_PASSWORD` match a MySQL account with access to the database.

The UPI and bank-transfer options record a payment reference for the seller to verify; they do not initiate or process a real online payment. A payment gateway can be integrated later using provider credentials from environment variables.
If the optional AI endpoint or key is not configured, inventory assistant answers use a deterministic summary of the authenticated store's database records. Forecasts are only displayed when sales were recorded on at least three separate days in the last 30 days; all forecasts are estimates. AI features never write inventory.

## Routes

- `/` — landing page
- `/login` — sign in
- `/admin/login` — separate administrator sign-in
- `/admin/dashboard` — platform dashboard, owner access controls, monitoring, reports, and AI insights
- `/register` — create a store-owner account
- `/customer/register` — create a customer account
- `/customer/home` — browse local products, category-based recommendations, and availability requests
- `/dashboard` — authenticated inventory dashboard
- `/batches` — manage product batches and review expired/near-expiry stock
- `/stock-history` — read-only stock movement timeline
- `/insights` — store-owner demand estimates and inventory assistant
- `/store/customer-activity` — manage customer reservations and product requests
- `/scanner` — authenticated camera or manual product QR/barcode lookup
- `/products/{id}` — owner-scoped product details and printable/downloadable QR code
- `/marketplace` — browse surplus products from other stores
- `/my-extra-stock` — review your extra-stock listings and close/reopen selling
- `/orders` — purchase requests, seller confirmations and payment review
- `/invoices` — invoices issued after seller confirmation
- `/ledger` — per-store debit/credit ledger, updated by invoices and verified payments
- `/api/stock` — authenticated inventory API (session and CSRF protection required)
- `/api/customer/**` — customer product, recommendation, reservation, and request APIs
- `/api/ai/forecast`, `/api/ai/assistant` — store-owner-only inventory insights
- `/api/stock-history` — read-only stock-change history
- `/admin/api/overview` — admin-only live platform data
- `/admin/api/assistant` — admin-only grounded platform insights
- `/api/marketplace` — available surplus listings
- `/api/orders`, `/api/invoices`, `/api/ledger` — authenticated store-scoped records

The dashboard supports item creation, editing, removal, stock adjustment, search, per-item low-stock alerts, inventory-value totals and CSV export. Tracked products show batch numbers and expiry dates in the inventory table. Increasing their quantity records a new batch number and manufacture/expiry dates; decreases consume eligible batches in earliest-expiry order. Set a product's "Extra stock for marketplace" quantity to make that surplus available to stores in the same city. When a seller confirms a buyer's request, an invoice is issued and both stores' ledgers are updated; payment confirmations add ledger records too. Customer reservations temporarily allocate stock and are released on cancellation or expiry. Managing batches replaces the product's batch breakdown and reconciles physical quantity, so batch quantities must include all stock that is reserved or listed.

## Testing

Run `mvn test`. Automated tests use in-memory H2 to verify registration/login, store isolation, marketplace order reservations, invoice creation, payment approval and per-store ledger updates. The application itself is configured to use MySQL.
