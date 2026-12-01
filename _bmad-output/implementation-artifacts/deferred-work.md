- source_spec: `_bmad-output/implementation-artifacts/spec-manual-pipeline-trigger.md`
  summary: Thêm response envelope chuẩn `ApiResponse<T>` (success/message/data/errors/timestamp) cho toàn bộ `PipelineRunController` (kể cả lỗi qua `ApiExceptionHandler`), và `PageResponse<T>` (content/page/size/totalElements/totalPages) cho 2 endpoint trả danh sách (`GET /api/pipeline-runs`, `GET /api/pipeline-runs/{id}/rejected-records`), mặc định page=0/size=10, sort `startedAt DESC` cho pipeline-runs.
  evidence: Spec gốc chỉ về trigger API vượt ngưỡng token khuyến nghị (900–1600) sau khi gộp thêm yêu cầu envelope+pagination; người dùng chọn tách để giữ mỗi spec một goal.

- source_spec: `_bmad-output/implementation-artifacts/spec-manual-pipeline-trigger.md`
  summary: `PipelineTriggerService.runIngestion()` log toàn bộ `ValidCustomer` (tên, email, phone, ngày sinh) ở mức INFO — rò rỉ PII vào log.
  evidence: Code giữ nguyên 100% từ `GoogleDriveRunner.run()` cũ (dòng `validCustomers.forEach(customer -> log.info("{}", customer))`) — pre-existing, không phải lỗi do refactor lần này, review layer "blind-hunter" phát hiện lại.

- source_spec: `_bmad-output/implementation-artifacts/spec-manual-pipeline-trigger.md`
  summary: Ghi `customer`/`rejected_record` cho mỗi file không có transaction boundary — 2 lệnh `saveAll` riêng biệt, lỗi giữa chừng có thể để lại state không nhất quán.
  evidence: Pre-existing từ `GoogleDriveRunner.run()` cũ, không đổi khi refactor sang `PipelineTriggerService`; review layer "blind-hunter" và "edge-case-hunter" cùng phát hiện.

- source_spec: `_bmad-output/implementation-artifacts/spec-manual-pipeline-trigger.md`
  summary: `driveSource.listCustomerSheets()` ném IOException nằm ngoài try/catch từng file — trước đây làm crash lúc app start (CommandLineRunner), giờ propagate thành lỗi 500 thô (không qua ApiExceptionHandler) trên `POST /trigger`. Nên xử lý cùng lúc với việc chuẩn hoá error envelope đã defer ở trên.
  evidence: Do refactor từ CommandLineRunner sang HTTP endpoint làm lộ code path này ra ngoài, nhưng logic bên trong giữ nguyên theo đúng constraint "giữ nguyên 100%" của spec; mức độ nghiêm trọng thấp (endpoint trigger nội bộ, lỗi hiếm, không mất dữ liệu) nên không đáng revert+làm lại toàn bộ implementation — xử lý cùng đợt với error envelope hợp lý hơn.

- source_spec: `_bmad-output/implementation-artifacts/spec-manual-pipeline-trigger.md`
  summary: `GoogleDriveSource.listCustomerSheets` gọi `result.getFiles().stream()` — nếu Drive API trả về `files` null khi folder rỗng (tuỳ phiên bản/response), có thể NPE.
  evidence: File không nằm trong phạm vi diff của spec này (chỉ được gọi lại, không sửa); review layer "edge-case-hunter" phát hiện, chưa xác nhận có tái hiện được trên thực tế Drive API hay không.

- source_spec: none
  summary: Triển khai code và cấu hình theo kiến trúc Lakehouse (DAG Airflow, ghi Bronze/Silver/Gold lên MinIO bằng Hudi, nối Spring Boot với Airflow, chỉnh `docker-compose.yml`, `application.yml`, `infrastructure/*`), chia thành các story nhỏ theo plan trong `docs/architecture-lakehouse.md`.
  evidence: Tách khỏi spec "tài liệu kỹ thuật và plan" vì hai deliverable độc lập, code có blast radius lớn (đổi luồng ingest hiện tại); người dùng chọn [S] Split ở bước kiểm tra phạm vi.

- source_spec: `_bmad-output/implementation-artifacts/spec-lakehouse-architecture-doc.md`
  summary: Tài liệu kiến trúc Lakehouse chưa có phần vận hành: monitoring/alerting, thông báo khi pipeline lỗi, ngưỡng reject-rate, backup/restore Postgres/MinIO/Hudi, Hudi table services (compaction, clean, archival), quy trình xử lý lại bản ghi rejected.
  evidence: Reviewer Blind Hunter nêu thiếu; thực sự chưa có trong doc, nhưng ngoài phạm vi spec (kiến trúc đích + plan), nên làm cùng story hạ tầng tương ứng.

- source_spec: `_bmad-output/implementation-artifacts/spec-lakehouse-architecture-doc.md`
  summary: Tài liệu chưa có yêu cầu phi chức năng: khối lượng dữ liệu, tần suất ingest/lịch DAG, SLA độ tươi, ước tính tài nguyên Docker (host tối thiểu, compose profiles để chạy từng phần stack), tiêu chí hoàn thành có số đo.
  evidence: Reviewer Blind Hunter nêu các tiêu chí hoàn thành còn định tính; cần số liệu từ người dùng/nghiệp vụ nên chưa thể viết ở lượt này.

- source_spec: `_bmad-output/implementation-artifacts/spec-lakehouse-architecture-doc.md`
  summary: Tài liệu chưa nêu chiến lược schema evolution/data contract (đổi cột sheet, Hudi schema evolution, đồng bộ Hive Metastore) và chiến lược test (integration test với Testcontainers, contract test Airflow → Spring Boot, e2e).
  evidence: Reviewer Blind Hunter nêu thiếu; chỉ có ý nghĩa khi đã chốt công nghệ ghi Hudi (S4), nên để cho các story S4–S8.
