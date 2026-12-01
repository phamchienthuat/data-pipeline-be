# Kiến trúc Data Pipeline + Lakehouse — Đích, hiện trạng và kế hoạch

Tài liệu này mô tả kiến trúc đích theo sơ đồ "System Design Đề Xuất — Data Pipeline + Data Lakehouse", so sánh với hiện trạng trong repo `data-pipeline-be`, và đưa ra plan thực hiện cho 3 giai đoạn của roadmap. Phần đang chạy thật (Sheets → Postgres) nằm ở [`phase-1.md`](phase-1.md); tài liệu này không thay thế mà nối tiếp tài liệu đó.

## Mục lục

1. [Tổng quan và nguyên tắc](#1-tổng-quan-và-nguyên-tắc)
2. [Kiến trúc đích](#2-kiến-trúc-đích)
3. [Hiện trạng so với sơ đồ](#3-hiện-trạng-so-với-sơ-đồ)
4. [Luồng end-to-end](#4-luồng-end-to-end)
5. [Mô hình Bronze / Silver / Gold trên Hudi](#5-mô-hình-bronze--silver--gold-trên-hudi)
6. [Plan và quy trình thực hiện](#6-plan-và-quy-trình-thực-hiện)
7. [Story code kế tiếp](#7-story-code-kế-tiếp)
8. [Bảo mật và PII](#8-bảo-mật-và-pii)
9. [Nợ kỹ thuật](#9-nợ-kỹ-thuật)

## 1. Tổng quan và nguyên tắc

Mục tiêu: đưa dữ liệu từ file/Google Sheet vào một data lakehouse (MinIO + Hudi), query trực tiếp bằng Trino, phục vụ BI, và mở rộng dần sang real-time và quản trị truy cập.

Nguyên tắc:

- **Batch trước, streaming sau**: Giai đoạn 1 chỉ batch file; Kafka + Flink streaming để Giai đoạn 3.
- **Postgres chỉ giữ metadata** (trạng thái đích): trạng thái pipeline, `pipeline_run`, metadata Airflow, Hive Metastore. Dữ liệu chính nằm ở lakehouse. Hiện tại bảng `customer` và `rejected_record` vẫn nằm ở Postgres; việc ghi song song hay chuyển hẳn, cùng backfill dữ liệu cũ, được chốt ở S5–S7 ([mục 7](#7-story-code-kế-tiếp)).
- **Spring Boot là lớp điều khiển và validate nghiệp vụ**; Airflow điều phối, lập lịch, retry.
- **Dữ liệu đi theo tầng**: Bronze (raw) → Silver (đã validate) → Gold (curated); bản ghi lỗi vào vùng rejected riêng.
- **Hạ tầng dựng sớm, dùng dần**: Flink, Hive Metastore, Trino đã được provision trong repo trước thời điểm roadmap cần đến (xem [mục 3](#3-hiện-trạng-so-với-sơ-đồ)). Coi đó là "đã provision, chưa dùng", không làm lại.

## 2. Kiến trúc đích

Sơ đồ nguồn: `ChatGPT Image Oct 2, 2026, 09_19_09 AM.png` ở thư mục gốc repo ("System Design Đề Xuất"). File `Phase 1 Batch Pipeline Architecture.png` là sơ đồ Phase 1 cũ, chỉ dùng để đối chiếu.

Phạm vi nguồn dữ liệu: roadmap hiện chỉ có kế hoạch cho Google Sheets / Drive. CSV / Excel / JSON, Internal API / Database và streaming events nằm trong sơ đồ nhưng chưa thuộc giai đoạn hay story nào; cần chốt phạm vi trước khi thêm.

Sơ đồ chia 8 lớp:

| # | Lớp | Thành phần |
|---|---|---|
| 1 | Nguồn dữ liệu | Google Sheets / Drive, CSV / Excel / JSON, Internal API / Database, streaming events (tùy chọn) |
| 2 | Điều phối và kiểm soát | Spring Boot API, Apache Airflow |
| 3 | Ingestion và xử lý | File Ingestion / Validation (Spring Boot service); streaming: Kafka + Flink |
| 4 | Lưu trữ (Data Lake) | MinIO, Apache Hudi (Bronze / Silver / Gold) |
| 5 | Metadata và vận hành | PostgreSQL |
| 6 | Truy vấn và phục vụ | Trino, ClickHouse |
| 7 | Bảo mật và quản trị | Apache Ranger |
| 8 | BI và khai thác | Metabase / Superset |

```mermaid
flowchart LR
    subgraph L1["1. Nguồn dữ liệu"]
        SRC1["Google Sheets / Drive"]
        SRC2["CSV / Excel / JSON"]
        SRC3["Internal API / Database"]
        SRC4["Streaming events - tùy chọn"]
    end

    subgraph L2["2. Điều phối và kiểm soát"]
        SB["Spring Boot API"]
        AF["Apache Airflow"]
    end

    subgraph L3["3. Ingestion và xử lý"]
        ING["File Ingestion / Validation - Spring Boot service"]
        KF["Kafka"]
        FL["Flink"]
    end

    subgraph L4["4. Data Lake"]
        MINIO["MinIO"]
        HUDI["Hudi: Bronze - Silver - Gold"]
    end

    subgraph L5["5. Metadata và vận hành"]
        PG["PostgreSQL"]
    end

    subgraph L6["6. Truy vấn và phục vụ"]
        TR["Trino"]
        CH["ClickHouse"]
    end

    subgraph L7["7. Bảo mật và quản trị"]
        RG["Apache Ranger"]
    end

    subgraph L8["8. BI và khai thác"]
        BI["Metabase / Superset"]
    end

    SRC1 --> SB
    SRC2 --> ING
    SRC3 --> ING
    SRC4 -.-> KF
    AF <--> SB
    SB --> ING
    ING --> HUDI
    KF -.-> FL
    FL -.-> HUDI
    HUDI --- MINIO
    SB --> PG
    AF --> PG
    HUDI --> TR
    TR -.->|ETL / Sync từ Gold| CH
    TR --> BI
    CH --> BI
    RG -.-> TR
    RG -.-> MINIO
```

Nét liền là luồng thuộc Giai đoạn 1-2; nét đứt là phần mở rộng (Giai đoạn 3 hoặc tùy chọn).

## 3. Hiện trạng so với sơ đồ

Đối chiếu với `docker-compose.yml` và `infrastructure/*`:

### Đã có và đang dùng

| Thành phần | Chi tiết trong repo | Ghi chú |
|---|---|---|
| Spring Boot API | Spring Boot 4.1.0, Java 21, cổng `8081`; `PipelineRunController` có `POST /api/pipeline-runs/trigger`, `GET /api/pipeline-runs`, `GET /api/pipeline-runs/{id}`, `GET /api/pipeline-runs/{id}/rejected-records` | Xem [`phase-1.md`](phase-1.md) mục 5 |
| Ingestion / Validation | `PipelineTriggerService` điều phối source → validate → transform → persist | Ghi vào Postgres (`customer`, `rejected_record`, `pipeline_run`), chưa ghi MinIO/Hudi |
| PostgreSQL | `postgres:16-alpine`, cổng `5432`, DB `pipeline_db`; init script tạo thêm `airflow_db` và `metastore_db` (`infrastructure/postgres/init/01-create-databases.sh`) | Dùng chung một container cho app, Airflow, Hive Metastore |

### Đã provision, chưa nối vào pipeline

| Thành phần | Chi tiết trong repo | Còn thiếu |
|---|---|---|
| MinIO | image `cgr.dev/chainguard/minio:latest`, API `9000`, console `9001`; `minio-init` tạo bucket `lakehouse` | Spring Boot chưa ghi gì vào bucket |
| Airflow | `apache/airflow:2.10.5`, LocalExecutor, UI cổng `8082`, DAG ở `infrastructure/airflow/dags/` | Chỉ có DAG placeholder `hello_pipeline` (`schedule=None`), chưa gọi Spring Boot |
| Flink | image build từ `flink:1.20-java17` kèm Hudi `1.0.2`, Hadoop `3.3.6` và S3A; UI cổng `8088` (JobManager + TaskManager) | Chỉ có job test `infrastructure/flink/jobs/test_hudi_job.sql` ghi bảng `customers_hudi` (COPY_ON_WRITE) lên `s3a://lakehouse/hudi/customers_hudi`, sync vào Hive Metastore. Chưa có job xử lý dữ liệu khách hàng |
| Hive Metastore | `apache/hive:4.0.0` (build ở `infrastructure/hive`), metadata ở `metastore_db`, warehouse `s3a://lakehouse/warehouse/` | Dùng làm catalog cho Hudi qua `thrift://hive-metastore:9083` (không publish ra host). Đây là công nghệ ngoài sơ đồ, đã có sẵn |
| Trino | `trinodb/trino:480`, cổng `8100`; catalog `hudi` (qua Hive Metastore + MinIO) và `postgres` (JDBC tới `pipeline_db`) | Chưa có bảng Hudi dữ liệu thật để query ngoài bảng test |

### Chưa có

- Kafka (streaming).
- ClickHouse (serving OLAP).
- Metabase / Superset (BI).
- Apache Ranger (phân quyền, PII masking, audit).
- Luồng Airflow gọi Spring Boot, và Spring Boot ghi Bronze/Silver/Gold lên MinIO/Hudi.

### Lệch so với roadmap

Roadmap xếp Flink vào Giai đoạn 3 và Trino vào Giai đoạn 2, nhưng cả hai (cùng Hive Metastore) đã dựng từ trước. Ngoài ra, sơ đồ Phase 1 cũ vẽ Flink xử lý file trong Giai đoạn 1, còn sơ đồ đích đặt xử lý batch ở Spring Boot service và Flink cho streaming. Tài liệu này theo sơ đồ đích: Giai đoạn 1 xử lý batch bằng Spring Boot; Flink chỉ dùng cho streaming ở Giai đoạn 3 (hoặc làm công cụ ghi Hudi nếu team quyết định khác, xem rủi ro ở [mục 6.1](#61-giai-đoạn-1--foundation)).

## 4. Luồng end-to-end

Theo "Luồng chính đề xuất" của sơ đồ:

```mermaid
sequenceDiagram
    participant AF as Airflow
    participant SB as Spring Boot
    participant LK as MinIO + Hudi
    participant TR as Trino
    participant CH as ClickHouse
    participant BI as Metabase / Superset
    participant RG as Ranger

    AF->>SB: 1. Trigger job, đọc file nguồn
    SB->>SB: 2. Validate + transform
    SB->>LK: 3. Ghi Hudi - Bronze / Silver / Gold
    TR->>LK: 4. Query trực tiếp trên data lake
    TR->>CH: 5. Sync từ Gold phục vụ analytics tốc độ cao
    BI->>CH: 6. Hiển thị dashboard
    RG-->>TR: 7. Kiểm soát truy cập và bảo vệ PII
```

| Bước | Mô tả | Trạng thái |
|---|---|---|
| 1 | Airflow trigger job, đọc file nguồn | Chưa nối (DAG placeholder) |
| 2 | Spring Boot validate + transform | Có (ghi vào Postgres) |
| 3 | Ghi Hudi (Bronze / Silver / Gold) trên MinIO | Chưa có |
| 4 | Trino query trực tiếp data lake | Hạ tầng có, chưa có dữ liệu thật |
| 5 | ClickHouse phục vụ analytics tốc độ cao | Chưa có |
| 6 | Metabase / Superset hiển thị dashboard | Chưa có |
| 7 | Ranger kiểm soát truy cập, bảo vệ PII | Chưa có |

Lưu ý: hiện tại pipeline đảo chiều so với đích ở bước 1 — client gọi trực tiếp `POST /api/pipeline-runs/trigger`, không qua Airflow.

## 5. Mô hình Bronze / Silver / Gold trên Hudi

| Tầng | Nội dung | Nguồn từ | Ghi chú |
|---|---|---|---|
| Bronze (Raw) | Dữ liệu gốc từ sheet/file, lưu toàn bộ historical, chưa parse | Sheet rows sau khi đọc (`CustomerRawRecord`) | Giữ nguyên giá trị string để truy vết |
| Silver (Cleaned) | Bản ghi đã validate và chuẩn hóa (`ValidCustomer`) | Bronze qua `CustomerRecordBatchValidator` + `CustomerTransformer` | Sẵn sàng cho phân tích; khóa upsert theo `external_customer_id` |
| Gold (Curated) | Dữ liệu tổng hợp, data mart phục vụ phân tích | Silver | Nguồn để sync sang ClickHouse (tùy chọn) |
| Rejected | Bản ghi không hợp lệ kèm danh sách lỗi (`field`, `code`, `message`) | Kết quả validate | Hiện nằm ở bảng Postgres `rejected_record`; đích là vùng rejected riêng trong lakehouse |

Quy ước đề xuất, cần chốt khi làm S4–S7:

- **Truy vết theo run**: Bronze và Rejected thêm các cột `pipeline_run_id`, `ingested_at`, `source_file_id`, `row_number`. Khóa Bronze/Rejected là (`pipeline_run_id`, `row_number`), nên chạy lại cùng sheet tạo run mới chứ không ghi đè; có thể truy ngược từ `pipeline_run` sang dữ liệu lakehouse.
- **Silver**: khóa upsert `external_customer_id` (hiện chưa có unique constraint, xem [`phase-1.md`](phase-1.md#8-hạn-chế--nợ-kỹ-thuật-đã-biết)). Cần quyết định: xử lý id null/rỗng, id trùng trong cùng sheet (chọn precombine field, ví dụ `created_at`), và id trùng giữa các sheet của khách hàng khác nhau (có cần khóa ghép thêm nguồn không).
- **Lược đồ chi tiết** (cột, partition, retention) chưa được định nghĩa; chốt cùng S5–S7.

Đặc điểm Hudi cần tận dụng: upsert, incremental processing, time travel, quản lý table. Bảng test hiện tại dùng `COPY_ON_WRITE`, khóa chính `id`, và lock provider `InProcessLockProvider` (vì S3/MinIO không tạo file nguyên tử, chỉ phù hợp một writer duy nhất). Khi có nhiều writer cần xem lại cơ chế lock.

Đường dẫn bảng thật (ví dụ `s3a://lakehouse/hudi/<table>`) cần chốt khi làm story tương ứng; tài liệu này chỉ khẳng định đường dẫn của bảng test đã có.

## 6. Plan và quy trình thực hiện

### 6.1. Giai đoạn 1 — Foundation

**Mục tiêu:** xây pipeline batch cơ bản với Spring Boot + Airflow, MinIO + Hudi, PostgreSQL.

**Việc cần làm:**

1. Nối Airflow với Spring Boot: thay DAG `hello_pipeline` bằng DAG gọi API trigger, theo dõi trạng thái qua `GET /api/pipeline-runs/{id}`, cấu hình retry.
2. Cho Spring Boot ghi dữ liệu ra MinIO dưới dạng Hudi (Bronze, Silver, Rejected) bên cạnh hoặc thay Postgres cho dữ liệu khách hàng; Postgres giữ metadata `pipeline_run`.
3. Làm pipeline idempotent: upsert theo `external_customer_id` ở Silver (xử lý nợ ở [`phase-1.md`](phase-1.md) mục 8).
4. Dùng `google.sheets.customer-range` thay vì hardcode, bổ sung test cho validation/transform/ingestion.
5. Đăng ký bảng vào Hive Metastore để kiểm tra bằng Trino.

**Tiêu chí hoàn thành:**

- Trigger từ Airflow chạy xong và `pipeline_run` ghi nhận đúng trạng thái.
- Dữ liệu Bronze/Silver nằm trong bucket `lakehouse` dưới dạng Hudi, bản ghi lỗi nằm ở vùng rejected.
- Chạy lại cùng một sheet không tạo bản ghi trùng ở Silver.

**Rủi ro:**

- Cách ghi Hudi từ Spring Boot chưa được chọn (thư viện Hudi trực tiếp, hay giao Flink batch đã provision). Chọn công nghệ ngoài sơ đồ hoặc đổi vai trò Flink cần hỏi lại trước khi làm.
- S3/MinIO không hỗ trợ lock nguyên tử: giới hạn một writer cho mỗi bảng. Hiện chưa có cơ chế chặn hai lần trigger đồng thời (Airflow retry chồng lên gọi tay); cần từ chối trigger khi đã có `pipeline_run` ở trạng thái `RUNNING` cho cùng nguồn.
- Retry và lập lịch Airflow chỉ an toàn sau khi S3 (idempotent) xong, nếu không mỗi lần chạy lại sẽ chèn trùng khách hàng. S8 phụ thuộc S3.
- Ghi song song Postgres và Hudi chưa có quy tắc khi một bên lỗi (thứ tự ghi, cách bù, khi nào `pipeline_run` là `FAILED`); cần chốt ở S5–S6.
- Điểm chưa chốt của tích hợp Airflow → Spring Boot (S8): Airflow chạy trong Docker còn Spring Boot chạy trên host, cần địa chỉ truy cập; endpoint `trigger` hiện không có xác thực; `trigger` đồng bộ hay bất đồng bộ quyết định cách poll; cần timeout poll và coi `FAILED` / `COMPLETED_WITH_ERRORS` là kết quả không thành công hay không.
- Image Flink dùng Java 17 còn Spring Boot dùng Java 21; nếu chọn thư viện Hudi trong Spring Boot, cần kiểm tra xung đột classpath Hadoop/S3A.
- `ddl-auto: update` và không có migration tool.

### 6.2. Giai đoạn 2 — Query & BI

**Mục tiêu:** khai thác dữ liệu trực tiếp từ data lake bằng Trino và Metabase / Superset.

**Việc cần làm:**

1. Xác nhận catalog `hudi` của Trino đọc được bảng Silver/Gold thật qua Hive Metastore.
2. Định nghĩa schema/view cho phân tích (có thể kết hợp catalog `postgres` để join với metadata).
3. Thêm Metabase hoặc Superset vào `docker-compose.yml`, kết nối Trino, dựng dashboard mẫu.
4. Tài liệu hóa cách truy vấn và quyền truy cập tạm thời (chưa có Ranger).

**Tiêu chí hoàn thành:**

- Query SQL trên bảng Hudi thật qua Trino trả kết quả đúng với dữ liệu nguồn.
- Có ít nhất một dashboard hiển thị dữ liệu từ data lake.

**Rủi ro:**

- Chọn Metabase hay Superset chưa quyết định (cả hai đều nằm trong sơ đồ).
- Trước khi có Ranger, mọi user BI đọc được cột PII (email, phone, ngày sinh). Biện pháp tạm: dashboard chỉ dùng view Gold không chứa PII, tài khoản BI không cấp quyền đọc Silver/Bronze, hoặc không mở BI cho người dùng ngoài nhóm phát triển cho tới khi có masking.
- Hiệu năng Trino phụ thuộc cấu hình, hiện chỉ có single-node dev.

### 6.3. Giai đoạn 3 — Real-time & Advanced

**Mục tiêu:** mở rộng real-time, tăng tốc analytics, tăng cường bảo mật và quản trị.

**Việc cần làm:**

1. Thêm Kafka và job Flink streaming ghi vào Hudi (tận dụng image Flink + Hudi đã build).
2. Thêm ClickHouse làm serving layer, ETL/sync từ Gold (tùy chọn) và chuyển dashboard sang ClickHouse khi cần tốc độ.
3. Thêm Apache Ranger: RBAC, PII masking, audit access cho Trino và MinIO/Hudi.

**Tiêu chí hoàn thành:**

- Sự kiện real-time đi từ Kafka qua Flink vào Hudi và query được qua Trino.
- Dashboard dùng ClickHouse có độ trễ truy vấn thấp hơn Trino cho cùng tập aggregate.
- Quyền truy cập và masking PII được thực thi và có audit log.

**Rủi ro:**

- Chi phí vận hành tăng đáng kể (Kafka, ClickHouse, Ranger).
- Đồng bộ Gold sang ClickHouse có thể lệch dữ liệu nếu thiếu cơ chế incremental.
- Tích hợp Ranger với Trino 480 cần kiểm chứng tương thích phiên bản trước khi cam kết.
- Ranger cần thêm service phụ (admin DB, kho audit như Solr/OpenSearch, usersync) và nguồn định danh người dùng (LDAP/SSO) chưa có trong repo; khả năng kiểm soát truy cập MinIO/Hudi trực tiếp của Ranger cần kiểm chứng, có thể chỉ kiểm soát được qua Trino.

### Quy trình thực hiện chung cho mỗi giai đoạn

1. Chốt phạm vi giai đoạn và các câu hỏi mở (ghi vào rủi ro ở trên).
2. Tách việc thành story nhỏ ở [mục 7](#7-story-code-kế-tiếp), mỗi story một goal.
3. Hạ tầng thay đổi đi qua `docker-compose.yml` / `infrastructure/*`, kiểm tra bằng `docker compose up -d`.
4. Mỗi story có kiểm chứng riêng (test tự động hoặc kiểm tra thủ công có tiêu chí rõ).
5. Kết thúc giai đoạn: đối chiếu tiêu chí hoàn thành, cập nhật bảng hiện trạng ở [mục 3](#3-hiện-trạng-so-với-sơ-đồ).

## 7. Story code kế tiếp

Mỗi story một goal. Thứ tự gợi ý theo phụ thuộc. Phụ thuộc bắt buộc: S8 (Airflow, retry/lập lịch) chỉ bật sau S3 (idempotent); S5–S7 chỉ làm sau S4 (chốt công nghệ ghi Hudi); S9 cần S6; S11 cần S6.

| # | Giai đoạn | Story | Goal |
|---|---|---|---|
| S1 | 1 | Dùng `google.sheets.customer-range` | `PipelineTriggerService` đọc range từ property thay vì literal |
| S2 | 1 | Test cho validation/transform/ingestion | Có test cho `CustomerRecordValidator`, `CustomerTransformer`, `CustomerRawIngestionService` |
| S3 | 1 | Idempotent theo `external_customer_id` | Chạy lại cùng sheet không sinh bản ghi trùng |
| S4 | 1 | Quyết định cách ghi Hudi | Chốt công nghệ ghi Hudi từ pipeline (cần hỏi trước nếu ngoài sơ đồ) |
| S5 | 1 | Ghi Bronze lên MinIO/Hudi | Raw rows được lưu vào bảng Bronze |
| S6 | 1 | Ghi Silver lên MinIO/Hudi | `ValidCustomer` được upsert vào bảng Silver |
| S7 | 1 | Ghi Rejected lên lakehouse | Bản ghi lỗi được lưu vào vùng rejected |
| S8 | 1 | DAG Airflow gọi Spring Boot | DAG thay `hello_pipeline`, trigger và poll trạng thái run |
| S9 | 2 | Truy vấn Hudi bằng Trino | Query bảng Silver qua catalog `hudi` trả kết quả đúng |
| S10 | 2 | Thêm công cụ BI | Metabase hoặc Superset kết nối Trino, có dashboard mẫu |
| S11 | 2 | Tầng Gold | Bảng Gold tổng hợp từ Silver |
| S12 | 3 | Kafka + Flink streaming | Một luồng event đi vào Hudi |
| S13 | 3 | ClickHouse serving | Sync Gold sang ClickHouse |
| S14 | 3 | Ranger | Phân quyền và masking PII cho Trino |

## 8. Bảo mật và PII

Dữ liệu khách hàng chứa PII: `email`, `phone`, `full_name`, `date_of_birth`.

Hiện trạng:

- Chưa có Ranger, chưa có phân quyền hay masking; cả `customer` lẫn `rejected_record` lưu PII dạng plain text.
- Credential dev (user/password Postgres, MinIO, Airflow admin) có giá trị mặc định trong `docker-compose.yml`, chỉ phù hợp local. Cần override bằng biến môi trường ở môi trường khác.
- Catalog Trino `postgres` (JDBC tới `pipeline_db`) cho phép đọc trực tiếp PII ở bảng `customer` và `rejected_record`, không qua lớp phân quyền nào; Trino, MinIO, Airflow và endpoint `trigger` của Spring Boot hiện chưa có xác thực dùng chung.
- Google service account dùng scope read-only (`drive.readonly`, `spreadsheets.readonly`), đường dẫn cấu hình qua `GOOGLE_CREDENTIALS_PATH`.

Hướng xử lý:

- Giai đoạn 2: hạn chế quyền Trino/BI cho user cần thiết, không public cổng ra ngoài máy dev.
- Giai đoạn 3: Ranger thực thi RBAC, PII masking trên cột nhạy cảm và audit access cho MinIO/Hudi qua Trino.
- Cân nhắc không lưu PII ở vùng rejected lâu hơn cần thiết.

## 9. Nợ kỹ thuật

Các nợ của Phase 1 (không có scheduler, dead config `google.sheets.customer-range`, không idempotent, không có migration tool, thiếu test coverage, `SheetContent` chưa dùng, danh sách quốc gia phụ thuộc JVM) được liệt kê đầy đủ ở [`phase-1.md`](phase-1.md#8-hạn-chế--nợ-kỹ-thuật-đã-biết) mục 8. Nhiều mục trong số đó là tiền đề của Giai đoạn 1 ở tài liệu này (S1, S2, S3, S8).

Nợ bổ sung từ hạ tầng dựng sớm:

- Flink, Hive Metastore, Trino đã provision nhưng chưa dùng; cần quyết định vai trò Flink ở Giai đoạn 1 hay 3.
- Job `test_hudi_job.sql` chỉ là dữ liệu giả để kiểm tra kết nối.
- Image MinIO dùng tag `latest`, chưa pin phiên bản.
- `infrastructure/airflow/dags/__pycache__/` chưa được `.gitignore` bao phủ (chỉ `infrastructure/airflow/logs/` đã bị ignore).
