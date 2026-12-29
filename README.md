# Goa Cruise Booking System

A **Java Spring Boot + WhatsApp Business Cloud API + MySQL** backend for booking Goa cruise tickets through an interactive rule-based WhatsApp chatbot, with direct confirmed boarding-pass tickets (PNG with `CONFIRMED` stamp + formatted WhatsApp ticket) and an Admin Dashboard.

---

## 1. Tech Stack

- **Java 17** & **Spring Boot 4.0.11**
- **Spring Data JPA** + **MySQL 8**
- **Spring Security** (Admin Dashboard & `/api/admin/**`)
- **WhatsApp Business Cloud API** (Meta Graph API `v25.0`)
- **Java AWT (`TicketImageService`)** for generating stamped boarding-pass PNG tickets

---

## 2. Prerequisites

- **Java 17** installed (`java -version`)
- **MySQL Server** running on `localhost:3306`
- **ngrok** (`v3.31.0+`, update via `ngrok update`) or **Cloudflare Tunnel** (`cloudflared`)
- **Meta Developer Account** with a WhatsApp Business app

---

## 3. Configuration (`application.properties`)

Edit [`src/main/resources/application.properties`](src/main/resources/application.properties) or set the corresponding environment variables:

```properties
server.port=8080

# MySQL Database
spring.datasource.url=jdbc:mysql://${DB_HOST:localhost}:${DB_PORT:3306}/${DB_NAME:goa_cruise_booking}?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Kolkata
spring.datasource.username=${DB_USERNAME:root}
spring.datasource.password=${DB_PASSWORD:root}

# Admin Dashboard Login
app.admin.username=${ADMIN_USERNAME:admin}
app.admin.password=${ADMIN_PASSWORD:admin123}

# WhatsApp Cloud API
whatsapp.api.base-url=https://graph.facebook.com/v25.0
whatsapp.api.phone-number-id=${WHATSAPP_PHONE_NUMBER_ID:YOUR_PHONE_NUMBER_ID}
whatsapp.api.access-token=${WHATSAPP_ACCESS_TOKEN:YOUR_ACCESS_TOKEN}
whatsapp.api.verify-token=${WHATSAPP_VERIFY_TOKEN:goa-cruise-verify-token}
whatsapp.api.enabled=${WHATSAPP_ENABLED:true}
```

> **Note:** On startup, `DataInitializer` automatically creates the database tables (via Hibernate `ddl-auto=update`) and seeds sample Goa cruises, upcoming slots (including remaining slots for today), and rule-based FAQs.

---

## 4. Meta WhatsApp Business Cloud API Setup

1. Go to [developers.facebook.com/apps](https://developers.facebook.com/apps) and open your app (e.g., `cruisegoa`).
2. In the left sidebar, open **WhatsApp → API Setup**:
   - Click **Generate access token** and copy it into `whatsapp.api.access-token` (or `WHATSAPP_ACCESS_TOKEN`).
   - Copy **Phone number ID** into `whatsapp.api.phone-number-id` (or `WHATSAPP_PHONE_NUMBER_ID`).
   - Under **To**, click **Manage phone number list** and add + verify your personal WhatsApp number with OTP.
   - Click **Send message** once to send the `"Hello World"` template to your WhatsApp and open the chat thread.
3. Start your Spring Boot app and ngrok tunnel (see Section 5), then go to **WhatsApp → Configuration → Webhook → Edit**:
   - **Callback URL:** `https://<your-ngrok-domain>/api/whatsapp/webhook`
   - **Verify token:** `goa-cruise-verify-token` (must match `whatsapp.api.verify-token`)
   - Click **Verify and save**.
4. Under **Webhook fields**, scroll alphabetically to **`messages`** and toggle **Subscribe** **ON**.

---

## 5. How to Run the Project

### Terminal 1 — Start Spring Boot
```powershell
cd "C:\Users\chhay\OneDrive\Desktop\AI Projects\goa-cruise-booking\goa-cruise-booking"
.\mvnw.cmd spring-boot:run
```

### Terminal 2 — Start HTTPS Tunnel (for Meta Webhook)
```powershell
ngrok http 8080
```
Copy the `https://...ngrok-free.dev` forwarding URL into Meta **WhatsApp → Configuration → Webhook** as `https://<your-ngrok-domain>/api/whatsapp/webhook`.

### Run Automated Tests (H2 in-memory DB)
```powershell
.\mvnw.cmd test
```

---

## 6. Testing on WhatsApp

1. Open the chat with the Meta test number (e.g., `+1 555 666 4138`) on your verified WhatsApp number.
2. Send **`Hello`** — the bot replies with the 5-option menu:
   - `1. Ticket price`
   - `2. Cruise timings`
   - `3. Available slots`
   - `4. Book a ticket`
   - `5. Contact support`
3. Reply **`4`** and follow the prompts:
   - Select cruise number (e.g., `1`)
   - Enter date (`today`, `tomorrow`, `15 January`, or `YYYY-MM-DD`)
   - Select slot number (e.g., `1`)
   - Enter passenger count (e.g., `2`)
   - Enter passenger name(s) (e.g., `Chhaya Patel, Lucky Patel`)
4. The bot immediately creates a **`CONFIRMED`** booking and sends:
   - A **stamped boarding-pass PNG image** (`CONFIRMED — GOA CRUISE VERIFIED`)
   - A formatted **boarding-pass text message** with `Ticket No` (`TKT-...`) and `Booking Ref` (`GCB-...`).

---

## 7. REST APIs & Admin Dashboard

- **Home:** `http://localhost:8080/`
- **Admin Dashboard:** `http://localhost:8080/admin.html` (default login: `admin` / `admin123`)

| Method | Endpoint | Auth | Purpose |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/cruises` | Public | List active cruises |
| `GET` | `/api/slots/available` | Public | List remaining available slots (optional `?date=YYYY-MM-DD&cruiseId=1`) |
| `POST` | `/api/bookings` | Public | Create a direct `CONFIRMED` booking + ticket |
| `GET` | `/api/bookings/{id}` | Public | Get booking details |
| `GET` | `/api/bookings/{id}/ticket.png` | Public | View/download stamped boarding-pass PNG ticket |
| `GET` / `POST` | `/api/whatsapp/webhook` | Public | Meta WhatsApp webhook verification & incoming messages |
| `GET` | `/api/admin/bookings` | `ADMIN` | List all bookings (optional `?status=CONFIRMED`) |
| `PUT` | `/api/admin/bookings/{id}/confirm` | `ADMIN` | Confirm booking & send WhatsApp ticket |
| `PUT` | `/api/admin/bookings/{id}/cancel` | `ADMIN` | Cancel booking & release seats |

---

## 8. Common Troubleshooting

- **`401 Unauthorized` (`code: 190`, `Authentication Error`):** Your Meta temporary access token expired or was regenerated. Copy the latest token from **WhatsApp → API Setup**, update `whatsapp.api.access-token`, and restart `.\mvnw.cmd spring-boot:run`.
- **`.\mvnw.cmd is not recognized`:** Make sure you `cd` into the project folder containing `pom.xml` and `mvnw.cmd` first.
- **`ERR_NGROK_121` (ngrok version too old):** Run `ngrok update` and then `ngrok http 8080`.
