# Hosting the patient system

The browser UI and Spring Boot API are served together. A Docker-compatible
host can run the app for phones and computers while a separate managed MySQL
database stores its data. Railway is one option for hosting both services.

## Before deploying

- The app requires the existing MySQL tables, account records, and patient data.
  This repository does not include the database schema or a migration script.
  Back up the current database, then provision MySQL and migrate the required
  schema and data before pointing the public app at it. Verify the migration
  and restore process before using real patient records.
- Keep the database private; only the app service should connect to it. Do not
  publish database credentials, backups, or patient data in source control.
- Confirm that your organization is permitted to host patient records with the
  selected provider and has configured appropriate access, backups, retention,
  and incident-response procedures. A public URL is not permission to expose
  patient data.

## Deploy on Railway

1. Push this project to a private GitHub repository. Do not commit the ignored
   local `config/` directory, credentials, or database dumps.
2. In Railway, create a project from that repository and add a MySQL service.
3. Configure the app service to build from the repository root using the
   included `Dockerfile`.
4. Set these app-service variables, referencing the MySQL service's generated
   values rather than copying credentials into source files:

   | Variable | Value |
   | --- | --- |
   | `SPRING_DATASOURCE_URL` | `jdbc:mysql://${{MySQL.MYSQLHOST}}:${{MySQL.MYSQLPORT}}/${{MySQL.MYSQLDATABASE}}` |
   | `SPRING_DATASOURCE_USERNAME` | `${{MySQL.MYSQLUSER}}` |
   | `SPRING_DATASOURCE_PASSWORD` | `${{MySQL.MYSQLPASSWORD}}` |
   | `SESSION_COOKIE_SECURE` | `true` |

   Replace `MySQL` with the exact name of the database service in Railway.
   The database must already contain the application's required tables and
   migrated data before the app can start successfully.
5. Generate a public domain for the app service and enable HTTPS. Railway uses
   the included `/login.html` health check. Visit the generated HTTPS URL and
   verify that sign-in works on another laptop and a phone.
6. Create individual staff accounts, test role-based access, and confirm the
   database is not publicly reachable. Never share staff login credentials.

The app listens on the host-provided `PORT` and trusts forwarded proxy headers
for HTTPS. Session cookies are marked secure when `SESSION_COOKIE_SECURE=true`;
use this on a public HTTPS deployment. For local development, set
`SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and
`SPRING_DATASOURCE_PASSWORD` for your local MySQL database.
