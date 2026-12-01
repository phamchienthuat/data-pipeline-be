---
title: 'Tài liệu kỹ thuật và plan kiến trúc Lakehouse'
type: 'chore'
created: '2026-12-01'
status: 'done'
review_loop_iteration: 0
baseline_commit: '654523d3e7587e6922936b29fb525ff20fa73a62'
context: ['{project-root}/docs/phase-1.md']
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** `docs/phase-1.md` chỉ mô tả luồng Sheets → Postgres, trong khi sơ đồ System Design đề xuất kiến trúc Data Pipeline + Lakehouse (Airflow, MinIO + Hudi, Trino, ClickHouse, BI, Ranger). Hạ tầng đã dựng sớm trong repo nhưng chưa có tài liệu nào mô tả kiến trúc đích, khoảng cách hiện trạng và quy trình thực hiện.

**Approach:** Viết `docs/architecture-lakehouse.md` (tiếng Việt, Mermaid) bao phủ cả 3 giai đoạn roadmap: kiến trúc đích, hiện trạng so với sơ đồ, plan và quy trình thực hiện theo từng giai đoạn. Chỉ thêm tài liệu, không đổi code hay cấu hình.

## Boundaries & Constraints

**Always:** Viết tiếng Việt, giữ phong cách `docs/phase-1.md` (tên class trong backtick, bảng cho cấu hình, link mục nội bộ). Mọi khẳng định về hiện trạng phải khớp file thật trong repo. Phần code ghi thành story nhỏ, mỗi story một goal. Ghi rõ hạ tầng Flink, Hive Metastore, Trino đã dựng sớm hơn roadmap.

**Ask First:** Thay đổi tên hoặc phạm vi 3 giai đoạn của sơ đồ. Chọn công nghệ ngoài sơ đồ (ngoài Hive Metastore đã có).

**Never:** Sửa code, `docker-compose.yml`, `application.yml`, `infrastructure/*`, `docs/phase-1.md` hay spec `spec-manual-pipeline-trigger.md`. Bịa thông số chưa kiểm chứng (cổng, phiên bản, đường dẫn).

</frozen-after-approval>

## Code Map

- `docker-compose.yml` -- postgres 16 (5432), minio (9000/9001, bucket `lakehouse`), airflow 2.10.5 (8082), flink 1.20 (8088), hive-metastore 4.0.0, trino 480 (8100).
- `infrastructure/airflow/dags/hello_pipeline.py` -- DAG placeholder, chưa gọi Spring Boot.
- `infrastructure/flink/{Dockerfile,jobs/test_hudi_job.sql}` -- image có Hudi 1.0.2 + S3A; job test ghi `customers_hudi` lên MinIO.
- `infrastructure/trino/catalog/{hudi,postgres}.properties` -- catalog Hudi qua Hive Metastore, JDBC tới `pipeline_db`.
- `infrastructure/hive/conf/hive-site.xml` -- metastore ở `metastore_db`, warehouse `s3a://lakehouse/warehouse/`.
- `src/main/java/com/codewithme/datapipelinebe/ingestion/service/PipelineTriggerService.java` -- điều phối source → validate → transform → persist.
- `src/main/java/com/codewithme/datapipelinebe/api/controller/PipelineRunController.java` -- `POST /trigger`, `GET /`, `GET /{id}`, `GET /{id}/rejected-records`.
- `docs/phase-1.md` -- tài liệu hiện có; mục 8 liệt kê nợ kỹ thuật cần dẫn chiếu.
- Chưa có: Kafka, ClickHouse, Metabase/Superset, Ranger; Spring Boot chưa ghi MinIO/Hudi; Airflow chưa gọi Spring Boot.

## Tasks & Acceptance

**Execution:**
- [x] `docs/architecture-lakehouse.md` -- tạo mới với các mục: tổng quan và nguyên tắc; sơ đồ kiến trúc đích (Mermaid) theo 8 lớp; bảng hiện trạng so với sơ đồ (đã có, chưa nối, chưa có); luồng end-to-end 7 bước; mô hình Bronze/Silver/Gold trên Hudi; plan và quy trình thực hiện cho Giai đoạn 1, 2, 3 (mục tiêu, việc cần làm, tiêu chí hoàn thành, rủi ro); danh sách story code kế tiếp; bảo mật và PII; nợ kỹ thuật dẫn về `phase-1.md` mục 8 -- cung cấp tài liệu kiến trúc đích và kế hoạch thực hiện.

**Acceptance Criteria:**
- Given tài liệu hoàn thành, when đối chiếu với `docker-compose.yml` và `infrastructure/*`, then mọi service, cổng, phiên bản nêu trong bảng hiện trạng khớp file thật.
- Given tài liệu hoàn thành, when đọc mục plan, then mỗi giai đoạn có mục tiêu, việc cần làm và tiêu chí hoàn thành khớp roadmap của sơ đồ.
- Given thay đổi của spec này, when chạy `git status`, then chỉ có `docs/architecture-lakehouse.md` được thêm mới trong số file do spec tạo.

## Spec Change Log

## Design Notes

Hạ tầng Flink, Hive Metastore và Trino đã được dựng trước, dù roadmap xếp Flink và Trino vào Giai đoạn 2 và 3. Tài liệu nên coi đó là "đã provision, chưa dùng" thay vì làm lại.

## Verification

**Manual checks (if no CLI):**
- Mở `docs/architecture-lakehouse.md`, kiểm tra các khối Mermaid render được và các link mục nội bộ trỏ đúng.
- So bảng hiện trạng với `docker-compose.yml` từng service.

## Suggested Review Order

**Kiến trúc đích và hiện trạng**

- Điểm vào: sơ đồ 8 lớp và phạm vi nguồn dữ liệu.
  [`architecture-lakehouse.md:29`](../../docs/architecture-lakehouse.md#L29)

- Đối chiếu hiện trạng với `docker-compose.yml`: đã dùng, đã provision, chưa có.
  [`architecture-lakehouse.md:112`](../../docs/architecture-lakehouse.md#L112)

- Luồng 7 bước của sơ đồ và trạng thái từng bước.
  [`architecture-lakehouse.md:146`](../../docs/architecture-lakehouse.md#L146)

**Mô hình dữ liệu**

- Bronze/Silver/Gold/Rejected và quy ước truy vết theo run cần chốt.
  [`architecture-lakehouse.md:181`](../../docs/architecture-lakehouse.md#L181)

**Plan thực hiện**

- Giai đoạn 1: rủi ro lớn nhất (cách ghi Hudi, trigger đồng thời, retry trước idempotent).
  [`architecture-lakehouse.md:202`](../../docs/architecture-lakehouse.md#L202)

- Giai đoạn 2 và 3: rủi ro lộ PII khi có BI trước Ranger.
  [`architecture-lakehouse.md:230`](../../docs/architecture-lakehouse.md#L230)

- Danh sách story S1–S14 và phụ thuộc bắt buộc.
  [`architecture-lakehouse.md:283`](../../docs/architecture-lakehouse.md#L283)

**Bảo mật và nợ kỹ thuật**

- PII, catalog Trino `postgres`, thiếu xác thực.
  [`architecture-lakehouse.md:304`](../../docs/architecture-lakehouse.md#L304)

- Nợ bổ sung từ hạ tầng dựng sớm.
  [`architecture-lakehouse.md:321`](../../docs/architecture-lakehouse.md#L321)
