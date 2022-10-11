# Document Approval Flow (doc-approval-flow)

System for managing internal corporate document approvals (memos, SOP revisions, approval requests). Designed to replace manual routing slips with automated sequential sign-offs, email notifications, and printable audit trails.

## Features
- **Document Submissions**: Draft creation with metadata tagging and PDF attachments.
- **Multi-tier Routing**: Dynamic approval matrix routing based on department and monetary thresholds.
- **Sign-off Actions**: Manager approve or reject actions with required comments.
- **Notifications**: Automated email notifications for pending reviews and approval decisions.
- **PDF Audit Trail**: Exportable summary documents with approval logs and visual stamp markers.
- **Dashboard**: Track pending approvals, bottlenecks, and past document archives.

## Tech Stack
- Java 17 LTS
- Spring Boot 2.7.x
- PostgreSQL 14
- Spring Data JPA & Spring Security
- Thymeleaf / Bootstrap 5

## Environment Prerequisites
- JDK 17 or higher
- PostgreSQL 14
- Maven 3.8+
- Mounted network storage path for attachments (e.g. `/mnt/shared/doc-approval-uploads`)

## Setup and Configuration

1. **Database Setup**
   Create a PostgreSQL database named `doc_approval_db`:
   ```sql
   CREATE DATABASE doc_approval_db;
   ```

2. **Application Properties**
   Update `src/main/resources/application.properties` or provide environment variables:
   ```properties
   spring.datasource.url=jdbc:postgresql://localhost:5432/doc_approval_db
   spring.datasource.username=postgres
   spring.datasource.password=postgres
   
   # Mounted share location
   app.upload.dir=/mnt/shared/doc-approval-uploads
   
   # Mail Configuration
   spring.mail.host=mail.company.local
   spring.mail.port=25
   ```

3. **Build & Run**
   ```bash
   mvn clean package -DskipTests
   java -jar target/doc-approval-flow-1.1.0.jar
   ```

## Screenshots

## Nginx Deployment Configuration
For VM deployments behind Nginx, pass client real IP and setup proxy headers:
```nginx
server {
    listen 80;
    server_name doc-approval.company.local;

    location / {
        proxy_pass http://127.0.0.1:8080;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
    }
}
```