# Phase 1 — Customer Ingestion Pipeline

Tài liệu mô tả trạng thái hiện tại của `data-pipeline-be`: một dịch vụ Spring Boot đọc dữ liệu khách hàng từ các Google Sheet trong một thư mục Google Drive, validate, transform rồi lưu vào Postgres.

## 1. Tổng quan

- **Stack**: Spring Boot 4.1.0, Java 21, Spring Data JPA, PostgreSQL, Google Drive API v3, Google Sheets API v4, Lombok.
- **Kiểu chạy**: batch, trigger thủ công qua API — pipeline chỉ chạy khi gọi `POST /api/pipeline-runs/trigger` (`PipelineTriggerService`), không tự chạy khi ứng dụng khởi động.
- **Đầu vào**: các file Google Sheet nằm trong một Drive folder cấu hình sẵn, tên file khớp pattern `customers_YYYY_MM_DD*`.
- **Đầu ra**: bản ghi khách hàng hợp lệ trong bảng `customer`, bản ghi lỗi trong `rejected_record`, và lịch sử mỗi lần chạy trong `pipeline_run`. Có API read-only để tra cứu kết quả.

## 2. Luồng xử lý

```
POST /api/pipeline-runs/trigger (PipelineRunController → PipelineTriggerService.runIngestion())
  │
  ├─ 1. GoogleDriveSource.listCustomerSheets(folderId)
  │      → liệt kê file trong Drive folder, lọc theo mimeType = Google Sheet
  │        và tên file khớp regex ^customers_\d{4}_\d{2}_\d{2}.*$
  │
  └─ Với mỗi file:
       ├─ 2. PipelineRunService.start(...)         → tạo PipelineRunEntity, status=RUNNING
       ├─ 3. GoogleSheetsSource.read(fileId, "customers!A:G")
       │        → đọc raw rows (List<List<Object>>) từ sheet
       ├─ 4. CustomerRawIngestionService.ingest(...)
       │        → validate header (CustomerSchemaValidator), map từng row → CustomerRawRecord
       │          (ném SchemaValidationException nếu header sai)
       ├─ 5. CustomerRecordBatchValidator.validate(...)
       │        → validate từng field (CustomerRecordValidator) → ValidationSummary
       │          {validRecords, rejectedRecords}
       ├─ 6. CustomerTransformer.transform(...)
       │        → chỉ áp dụng cho validRecords: trim string, parse ngày/giờ,
       │          uppercase country code → ValidCustomer
       ├─ 7. Lưu CustomerEntity (từ ValidCustomer) và RejectedRecordEntity
       │        (từ rejectedRecords, kèm danh sách ValidationErrorEmbeddable)
       └─ 8. PipelineRunService.complete / completeWithErrors / fail
                → cập nhật status, totalRecords, successRecords, rejectedRecords
                  của PipelineRunEntity
```

Một file lỗi (schema sai, lỗi đọc source, lỗi không xác định) không làm dừng các file còn lại — lỗi được bắt riêng theo từng file và ghi vào `pipeline_run.status = FAILED`.

## 3. Input schema (Google Sheet)

Header dòng đầu tiên phải khớp **chính xác thứ tự** (`CustomerSchemaValidator`):

```
customer_id | full_name | email | phone | country | date_of_birth | created_at
```

Range đọc từ sheet luôn là tab/range `customers!A:G` (xem [mục 8](#8-hạn-chế--nợ-kỹ-thuật-đã-biết)).

### Quy tắc validate từng field (`CustomerRecordValidator`)

| Field | Bắt buộc | Quy tắc |
|---|---|---|
| `customer_id` | Có | Không được rỗng |
| `full_name` | Có | Không được rỗng |
| `email` | Có | Regex `^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$` |
| `phone` | Không | Nếu có: regex `^\+?\d{8,15}$` |
| `country` | Có | Phải là mã ISO 3166-1 alpha-2 hợp lệ (so khớp `Locale.getISOCountries()`, không phân biệt hoa/thường) |
| `date_of_birth` | Có | Định dạng `yyyy-MM-dd`, không được là ngày trong tương lai |
| `created_at` | Có | Định dạng ISO local date-time |

Record chỉ cần **một** lỗi field là bị đẩy toàn bộ vào `rejected_record` kèm danh sách lỗi (`field`, `code`, `message`); các field khác vẫn tiếp tục được validate để trả về đầy đủ lỗi trong một lần.

## 4. Mô hình dữ liệu

Không dùng công cụ migration (Flyway/Liquibase) — schema được Hibernate tự tạo/cập nhật qua `spring.jpa.hibernate.ddl-auto: update`.

- **`pipeline_run`** — một dòng cho mỗi lần chạy pipeline trên một file: `source_file_id`, `source_file_name`, `sheet_name`, `status` (`RUNNING` / `COMPLETED` / `COMPLETED_WITH_ERRORS` / `FAILED`), `total_records`, `success_records`, `rejected_records`, `started_at`, `finished_at`, `error_code`, `error_message`.
- **`customer`** — bản ghi hợp lệ: `external_customer_id`, `full_name`, `email`, `phone`, `country`, `date_of_birth`, `created_at`, `row_number`, FK `pipeline_run_id`.
- **`rejected_record`** — bản ghi bị từ chối, giữ nguyên giá trị raw (string, chưa parse): các field tương tự `customer` + `row_number` + FK `pipeline_run_id`.
- **`rejected_record_error`** — bảng con (`@ElementCollection`) của `rejected_record`: `field`, `code` (`REQUIRED` / `INVALID_FORMAT` / `INVALID_VALUE` / `FUTURE_DATE`), `message`.

Mã lỗi ở cấp file (`pipeline_run.error_code` khi `status = FAILED`): `INVALID_SCHEMA` (header sai), `SOURCE_READ_ERROR` (lỗi IO khi đọc sheet), `UNKNOWN_ERROR` (còn lại).

## 5. API

API để trigger thủ công pipeline và tra cứu kết quả các lần chạy.

| Method | Path | Mô tả |
|---|---|---|
| POST | `/api/pipeline-runs/trigger` | Trigger pipeline: liệt kê và xử lý toàn bộ sheet khách hàng trong folder Drive cấu hình, trả về danh sách `PipelineRunResponse` cho các file vừa xử lý |
| GET | `/api/pipeline-runs` | Danh sách tất cả lần chạy, mới nhất trước |
| GET | `/api/pipeline-runs/{id}` | Chi tiết một lần chạy — 404 nếu không tồn tại |
| GET | `/api/pipeline-runs/{id}/rejected-records` | Danh sách bản ghi bị từ chối của một lần chạy, kèm lỗi từng field — 404 nếu run không tồn tại |

Lỗi trả về dạng `{timestamp, status, message}` qua `ApiExceptionHandler` (chỉ xử lý `ResponseStatusException`).

## 6. Cấu hình

| Thuộc tính | Env var | Mặc định | Ghi chú |
|---|---|---|---|
| `spring.datasource.url/username/password` | `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | `jdbc:postgresql://localhost:5432/pipeline_db`, `pipeline`, `pipeline` | Khớp `docker-compose.yml` |
| `server.port` | — | `8081` | |
| `google.credentials-path` | `GOOGLE_CREDENTIALS_PATH` | đường dẫn tuyệt đối trên máy dev gốc | **Bắt buộc set khi chạy máy khác/CI**, service account JSON, scope `drive.readonly` + `spreadsheets.readonly` |
| `google.drive.folder-id` | `GOOGLE_DRIVE_FOLDER_ID` | folder id dev mặc định | Thư mục Drive chứa các sheet khách hàng |
| `google.sheets.customer-range` | `GOOGLE_SHEETS_CUSTOMER_RANGE` | `customers!A:G` | Khai báo nhưng **không được code sử dụng** — xem mục 8 |

## 7. Chạy local

```bash
docker compose up -d          # Postgres, db=pipeline_db, user/password=pipeline/pipeline, port 5432
export GOOGLE_CREDENTIALS_PATH=/path/to/service-account.json
./mvnw spring-boot:run         # app chạy ở :8081
```

App start xong sẽ **không** tự chạy gì — phải gọi API để trigger pipeline:

```bash
curl -X POST http://localhost:8081/api/pipeline-runs/trigger
```

Kết quả tra được ngay qua các API còn lại ở mục 5.

## 8. Hạn chế / nợ kỹ thuật đã biết

- **Không có scheduler**: chỉ trigger thủ công qua `POST /api/pipeline-runs/trigger`, không có lịch chạy tự động định kỳ.
- **`google.sheets.customer-range` là dead config**: `PipelineTriggerService` hardcode literal `"customers!A:G"` thay vì đọc từ property này.
- **Không idempotent**: chạy lại cùng một sheet sẽ insert trùng — không có unique constraint theo `external_customer_id`, không có upsert/dedup.
- **Không có migration tool**: `ddl-auto: update` tự sinh schema, rủi ro khi lên production hoặc khi nhiều instance cùng khởi động.
- **Thiếu test coverage**: chỉ có test smoke mặc định của Spring Boot (`DataPipelineBeApplicationTests`), chưa có test cho validation, transform, hay ingestion.
- **`SheetContent` record chưa được dùng**: định nghĩa ở `ingestion/raw/SheetContent.java` nhưng không có chỗ nào khởi tạo/tham chiếu.
- **Danh sách quốc gia hợp lệ phụ thuộc JVM**: dùng `Locale.getISOCountries()` runtime, không phải danh sách do team kiểm soát — có thể đổi giữa các phiên bản JDK.
