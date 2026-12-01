<!-- bmad:context -->
<!-- Verified 2026-08-18 against 654523d. Managed by bmad-project-context; edits inside this block are replaced on refresh. Keep anything you want preserved outside the markers. -->

## data-pipeline-be

Dịch vụ Spring Boot 4.1.0 (Java 21) ingest dữ liệu khách hàng từ Google Sheets/Drive, validate và transform, rồi lưu vào Postgres. Planning artifacts nằm ở `_bmad-output/planning-artifacts`; tài liệu kỹ thuật phase 1 ở `docs/phase-1.md`.

## Vị trí các thành phần

- Entry point ingest: `ingestion/service/PipelineTriggerService.java` — điều phối source -> validate -> transform -> persist cho từng sheet khách hàng trong folder Drive đã cấu hình; chỉ chạy khi có request `POST /api/pipeline-runs/trigger`, không tự chạy khi start app.
- API cho pipeline run (đọc + trigger thủ công): `api/controller/PipelineRunController.java`, bao gồm `POST /api/pipeline-runs/trigger`.
- Các bước pipeline: `source/` (client Drive/Sheets) -> `ingestion/mapper` -> `ingestion/validation` -> `ingestion/transform` -> `persistence/`.
- Kiến trúc, data model, API, cấu hình và nợ kỹ thuật đã biết của phase 1: `docs/phase-1.md`.

## Chạy và kiểm thử

- Chạy Postgres trước: `docker compose up -d` (khớp datasource mặc định db=pipeline_db, user/password=pipeline/pipeline trong application.yml).
- Set `GOOGLE_CREDENTIALS_PATH` trỏ tới service account JSON thật trước khi chạy — giá trị mặc định trong application.yml trỏ tới path trên máy dev gốc, sẽ fail trên máy khác/CI.
- Sau khi app chạy, phải gọi `POST /api/pipeline-runs/trigger` để pipeline thực sự ingest — start app không tự chạy gì.

## Cạm bẫy đã biết

- Gọi `POST /api/pipeline-runs/trigger` nhiều lần trên cùng một sheet sẽ insert trùng bản ghi khách hàng — không có unique constraint theo `external_customer_id`, không có upsert/dedup (xem `docs/phase-1.md` mục 8).

<!-- /bmad:context -->
