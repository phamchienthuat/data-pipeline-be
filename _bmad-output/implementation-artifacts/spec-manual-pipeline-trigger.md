---
title: 'API trigger pipeline thủ công'
type: 'feature'
created: '2026-08-18'
status: 'in-review'
review_loop_iteration: 0
context: ['{project-root}/docs/phase-1.md']
baseline_commit: '654523d3e7587e6922936b29fb525ff20fa73a62'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Pipeline ingest hiện chỉ chạy tự động khi app khởi động (`GoogleDriveRunner implements CommandLineRunner`) — không thể chạy lại theo yêu cầu, và mỗi lần start app đều gọi Google Drive/Sheets thật ngoài ý muốn.

**Approach:** Chuyển logic orchestration hiện có trong `GoogleDriveRunner.run()` sang một service (`PipelineTriggerService`), xoá hành vi auto-run khi start app, và thêm endpoint `POST /api/pipeline-runs/trigger` để gọi service này đồng bộ.

## Boundaries & Constraints

**Always:**
- Giữ nguyên 100% logic xử lý từng file hiện có trong `GoogleDriveRunner.run()` (list sheet -> tạo PipelineRunEntity -> đọc sheet -> ingest -> validate -> transform -> lưu customer/rejected -> complete/completeWithErrors/fail) khi di chuyển sang service mới, kể cả try/catch theo từng loại lỗi (`SchemaValidationException`, `IOException`, `Exception`).
- Endpoint chạy đồng bộ, trả về `200 OK` với body là `List<PipelineRunResponse>` cho tất cả file đã xử lý trong lần gọi đó.
- Range đọc sheet vẫn giữ nguyên literal `"customers!A:G"` như code hiện tại.

**Ask First:** Nếu muốn đổi tên class/package khác với Code Map bên dưới.

**Never:** Không sửa `google.sheets.customer-range` (dead config), không thêm idempotent/dedup, không thêm scheduler, không thêm response envelope/pagination (xem `deferred-work.md`) — ngoài phạm vi spec này.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Trigger thành công | POST /api/pipeline-runs/trigger, folder Drive có N sheet khớp pattern `customers_YYYY_MM_DD*` | 200, body gồm N `PipelineRunResponse`, mỗi phần tử status COMPLETED hoặc COMPLETED_WITH_ERRORS tuỳ dữ liệu | N/A |
| Folder không có sheet khớp | Drive folder rỗng hoặc không file nào khớp pattern | 200, body = `[]` | N/A |
| Sheet sai schema | Header một sheet không khớp `EXPECTED_HEADER` | Run của sheet đó: status=FAILED, errorCode=INVALID_SCHEMA; các sheet khác trong cùng lần trigger vẫn xử lý bình thường | Không throw ra ngoài controller |
| Lỗi đọc Google API | `GoogleSheetsSource.read` ném IOException | Run: status=FAILED, errorCode=SOURCE_READ_ERROR | Không throw ra ngoài controller |
| App khởi động | Spring context load xong | Không có lệnh gọi Google Drive/Sheets API nào tự động — chỉ log app start bình thường | N/A |

</frozen-after-approval>

## Code Map

- `src/main/java/com/codewithme/datapipelinebe/runner/GoogleDriveRunner.java` — xoá file này; toàn bộ method `run()` (dòng 46–129) là logic cần di chuyển nguyên vẹn sang service mới.
- `src/main/java/com/codewithme/datapipelinebe/ingestion/service/PipelineTriggerService.java` — file mới, cùng package với `CustomerRawIngestionService`. Constructor nhận đúng 8 dependency hiện có trong `GoogleDriveRunner` (`GoogleDriveSource`, `GoogleSheetsSource`, `CustomerRawIngestionService`, `CustomerRecordBatchValidator`, `CustomerTransformer`, `CustomerRepository`, `RejectedRecordRepository`, `PipelineRunService`) qua `@RequiredArgsConstructor`, cộng `@Value("${google.drive.folder-id}") String folderId`. Method `runIngestion()` trả về `List<PipelineRunEntity>`.
- `src/main/java/com/codewithme/datapipelinebe/api/controller/PipelineRunController.java` — thêm `@PostMapping("/trigger")`, inject `PipelineTriggerService`, map `runIngestion()` qua `PipelineRunResponse::from`.
- `src/main/java/com/codewithme/datapipelinebe/persistence/service/PipelineRunService.java`, `source/GoogleDriveSource.java`, `source/GoogleSheetsSource.java` — dùng lại nguyên vẹn, không đổi.

## Tasks & Acceptance

**Execution:**
- [x] `src/main/java/com/codewithme/datapipelinebe/ingestion/service/PipelineTriggerService.java` -- tạo mới, di chuyển logic từ `GoogleDriveRunner.run()` vào `runIngestion(): List<PipelineRunEntity>` -- tách orchestration khỏi CommandLineRunner để controller gọi lại được.
- [x] `src/main/java/com/codewithme/datapipelinebe/runner/GoogleDriveRunner.java` -- xoá file -- ngừng auto-run khi start app.
- [x] `src/main/java/com/codewithme/datapipelinebe/api/controller/PipelineRunController.java` -- thêm `POST /api/pipeline-runs/trigger` gọi `PipelineTriggerService.runIngestion()`, trả `List<PipelineRunResponse>` -- expose trigger thủ công qua API.
- [x] `src/test/java/com/codewithme/datapipelinebe/ingestion/service/PipelineTriggerServiceTest.java` -- test mới, mock `GoogleDriveSource`/`GoogleSheetsSource` để cover 5 scenario trong I/O matrix -- đảm bảo hành vi orchestration không đổi sau refactor.

**Acceptance Criteria:**
- Given folder Drive có sheet hợp lệ, when gọi `POST /api/pipeline-runs/trigger`, then response 200 trả `PipelineRunResponse` khớp số file đã xử lý, và dữ liệu trong `customer`/`rejected_record` giống hệt hành vi cũ của `GoogleDriveRunner`.
- Given app khởi động xong, when kiểm tra log, then không có log ingest nào chạy tự động (không còn `CommandLineRunner`).
- Given một sheet có header sai trong cùng lần trigger, when gọi API, then chỉ run của sheet đó FAILED/INVALID_SCHEMA, các sheet còn lại trong response vẫn COMPLETED/COMPLETED_WITH_ERRORS bình thường.

## Spec Change Log

- 2026-08-18: Đã tách phần "response envelope chuẩn + pagination" (`ApiResponse<T>`, `PageResponse<T>`) sang `deferred-work.md` do spec gộp vượt ngưỡng token khuyến nghị. Giữ nguyên phần trigger API như bản duyệt ban đầu.

## Verification

**Commands:**
- `./mvnw -q compile` -- expected: build thành công, không lỗi biên dịch.
- `./mvnw -q test` -- expected: toàn bộ test (cũ + mới) pass.

**Manual checks (if no CLI):**
- `docker compose up -d`, set `GOOGLE_CREDENTIALS_PATH`, chạy `./mvnw spring-boot:run`, xác nhận log KHÔNG có dòng ingest nào ngay sau khi start.
- Gọi `curl -X POST http://localhost:8081/api/pipeline-runs/trigger`, xác nhận trả JSON danh sách run, và `GET /api/pipeline-runs` thấy các run mới xuất hiện.
