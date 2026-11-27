# Thanh toán / thu tiền theo hóa đơn (quản lý công nợ ở cấp header)

## 1. Mục tiêu

- Màn thanh toán (phiếu chi AP) và thu tiền (phiếu thu AR) chọn **theo hóa đơn**, hiển thị **tổng số còn phải trả/thu của hóa đơn**, không liệt kê từng dòng hàng.
- Khóa / mở / đóng thanh toán dựa trên **trans header** của hóa đơn, không theo từng dòng chi tiết.
- Hóa đơn chỉ **đóng khi đã thanh toán đủ**; trả một phần thì vẫn mở với số còn lại.

Tiền đề nghiệp vụ: **1 hóa đơn chỉ có 1 tài khoản công nợ** (AP: 331x, AR: 131x). Hệ thống phải ép ràng buộc này (bước 2.4).

## 2. Hiện trạng (để đối chiếu)

- Số đã trả, khóa (`block_status`), đóng (`clearing_status`) đang lưu và tính trên **từng dòng** `ap_trans_details` / `ar_trans_details`.
- Dòng thanh toán trỏ về dòng gốc qua `referenceItemId`; `ClearingBalanceService` cộng số đã cấn trừ theo `referenceItemId`.
- API `list-by-type` (`ApTransHeaderService.listByVendorIdAndType`, `ArTransHeaderService.listByCustomerIdAndType`) trả mỗi dòng chi tiết 1 dòng.
- Môi trường beta/prod chạy `ddl-auto: update`, Flyway đang `enabled: false` (script trong `application/src/main/resources/db.migration`).

## 3. Thiết kế

### 3.1. Cột mới

`ap_trans_header` và `ar_trans_header`:

| Cột | Kiểu | Ý nghĩa |
|---|---|---|
| `payable_account_id` | bigint | Tài khoản công nợ của hóa đơn (331x / 131x) |
| `payable_base_amount` | numeric | Tổng công nợ nguyên tệ (trị tuyệt đối, đã bù trừ dòng âm) |
| `payable_local_amount` | numeric | Tổng công nợ quy đổi |
| `cleared_base_amount` | numeric, default 0 | Số đã thanh toán/cấn trừ nguyên tệ (chỉ chứng từ đã duyệt, chưa hủy) |
| `cleared_local_amount` | numeric, default 0 | Số đã thanh toán/cấn trừ quy đổi |
| `clearing_status` | int | 1 mở / 0 đóng (dùng `Constants.CONTRA_STATUS_*`) |
| `block_status` | int | 1 mở / 0 khóa – đang có phiếu chi/thu nháp trỏ vào (dùng `Constants.BLOCK_STATUS_*`) |

`ap_trans_details` / `ar_trans_details`: **không thêm cột**. (Bản thiết kế đầu có `reference_header_id`; khi triển khai đã bỏ.) Hóa đơn mà một dòng thanh toán trả cho được **suy ra** từ `referenceItemId` → header của dòng được tham chiếu. Lý do:
- `referenceItemId` vốn bắt buộc phải giữ (GL, sổ chi tiết, tỷ giá), nên đã đủ thông tin.
- Không phải điền cột mới ở mọi luồng tạo dòng (create, update, import, treasury, POS, đề nghị thanh toán…) và không cần backfill tham chiếu.
- Index mới `(company_id, reference_item_id)` trên `ap_trans_details` / `ar_trans_details` để tra nhanh.

Số còn lại = `payable_* − cleared_*` (giữ dấu theo chiều công nợ khi trả về FE).

**Dòng công nợ của header** (dùng để tính `payable_*`): các dòng có tài khoản công nợ (thuộc `listByReconAccountType` vendor/customer), cùng đối tượng với header, và **không tham chiếu dòng AP/AR khác**: `referenceItemId` null, bằng chính `id`, hoặc trỏ ra ngoài AP/AR (hóa đơn tạo từ SCM có `referenceItemId` = dòng phiếu nhập/xuất kho bên SCM, vẫn là công nợ của chính hóa đơn). Không tính các dòng đang đi trả/cấn trừ cho hóa đơn khác (tham chiếu tới dòng `ap_trans_details`/`ar_trans_details` có thật).

Lý do: không chỉ hóa đơn mới là khoản công nợ mở. Phiếu chi/thu cũng có thể mang công nợ mở:
- **Dòng còn lại** do FE sinh khi số tiền chi nhỏ hơn tổng hóa đơn (xem 2.5).
- Ứng trước (down payment), phiếu chi có `is_clearing`.

Các chứng từ này cũng được khởi tạo `payable_*` / trạng thái như hóa đơn, và xuất hiện trong danh sách chọn như hiện nay (API đang lấy cả `outGoingPayment`, `downPayment`, `postWithClearing`).

### 3.2. Quy tắc

- So sánh đóng/mở theo **nguyên tệ** (`base`); dòng không có nguyên tệ thì so theo quy đổi – giống `ClearingBalanceService.isFullyCleared` hiện tại.
- Dòng thanh toán **vẫn ghi `referenceItemId`** = dòng công nợ của hóa đơn. Bắt buộc, vì:
  - tách đối ứng GL (`OffsettingAccountService.checkAndCreateOffsettingDocument`) nhóm theo `referenceItemId` với phiếu N–M;
  - sổ chi tiết công nợ theo mặt hàng, đánh giá chênh lệch tỷ giá, truy vết GL dùng `referenceItemId`.
- Số đã trả và trạng thái tính theo **hóa đơn**: tổng mọi dòng thanh toán trỏ (`referenceItemId`) vào **bất kỳ** dòng công nợ nào của hóa đơn.
- Mọi giá trị ở header được **tính lại từ dữ liệu dòng** mỗi lần (không cộng dồn) → gọi lặp lại an toàn, tự sửa sai lệch.
- Giai đoạn chuyển tiếp: khi đổi trạng thái header thì **đồng bộ** `clearing_status` / `block_status` xuống mọi dòng công nợ của hóa đơn, để các query cũ đọc trạng thái dòng vẫn đúng.

### 3.3. Vòng đời

| Sự kiện | Xử lý trên header hóa đơn |
|---|---|
| Duyệt hóa đơn | Tính `payable_*`, `payable_account_id`; `cleared_* = 0`; `clearing_status = mở`; `block_status = mở` |
| Hủy hóa đơn (chứng từ hủy được duyệt) | `clearing_status = đóng`, `block_status = mở` (không còn chọn thanh toán) |
| Lập phiếu chi/thu nháp có hóa đơn | `block_status = khóa` |
| Sửa phiếu nháp bỏ hóa đơn / xóa phiếu nháp / từ chối | `block_status = mở` |
| Duyệt phiếu chi/thu | `cleared_* += số tiền`; đủ → `clearing_status = đóng`, chưa đủ → mở; `block_status = mở` |
| Hủy phiếu chi/thu đã duyệt | Tính lại `cleared_*` (loại phiếu hủy), mở lại hóa đơn nếu chưa đủ |
| Cấn trừ chéo AP–AR / cấn trừ công nợ | Như phiếu chi/thu, cập nhật header cả hai bên |

Cách tính (đã cài trong `HeaderClearingService`):
- `cleared_*` = tổng trị tuyệt đối các dòng AP **và** AR (cấn trừ chéo) có `referenceItemId` ∈ dòng công nợ của hóa đơn, `referenceItemId <> id`, `status = 1`, header `status = 1`, `trans_stage = 3`, `coalesce(cancel_status, 0) = 0` – cùng quy tắc `ClearingBalanceService.clearedAmounts`.
- Khóa khi có dòng tham chiếu như trên nhưng header đang nháp/chờ duyệt (`trans_stage` null, 1, 2) và `coalesce(cancel_status, 0) = 0`.
- Chỉ chứng từ đã duyệt (`trans_stage = 3`) mới có `clearing_status` / `block_status`; chưa duyệt / từ chối thì để null. Chứng từ hủy / bị hủy (`cancel_status ≠ 0`) luôn đóng.
- `payable_account_id` = tài khoản duy nhất của các dòng công nợ; nếu > 1 tài khoản thì null.

Module cấn trừ `ClearingHeader` / `ClearingDetails` (`/clearing-header`) – **FE có dùng** (sửa lại nhận định ban đầu):
- `POST /clearing-header` (`ClearingApi.create`) ở màn cấn trừ (`PostWithClearingPopup`, `VendorClearing`, `CustomerClearing`): lưu bản ghi cấn trừ (clearing_details tham chiếu dòng đã chọn), sau đó FE tạo chứng từ AP/AR loại cấn trừ với cùng các dòng – chứng từ AP/AR này đi qua `create` nên được kiểm tra và hook như phiếu chi. Bản ghi `clearing_details` không đổi trạng thái dòng AP/AR và không được tính vào số đã trả (số đã trả lấy từ chứng từ AP/AR cấn trừ).
- `POST /clearing-header/search-by-vendor|customer` (màn "Hủy cấn trừ" `PostClearingCancel`): liệt kê theo `clearing_details.clearing_status` của chính module, không đọc trạng thái dòng AP/AR. Sau thay đổi: mỗi hóa đơn 1 dòng (vì FE chọn theo hóa đơn) – chỉ thay đổi hiển thị.
- `changeStage` (từ chối) của module tự mở lại dòng AP/AR mà không tính lại header – FE không gọi; nếu có dùng thì lần tính lại kế tiếp sẽ ghi đè theo hóa đơn.

## 4. Các bước thực hiện

### Giai đoạn 1 – Nền tảng (chạy song song, chưa đổi hành vi người dùng)

**1.1. Model** – ĐÃ LÀM
- [x] `model/ApTransHeader.java`, `model/ArTransHeader.java`: thêm các field ở 3.1. Chỉ ở entity, **không** đưa vào DTO/request để luồng cập nhật hiện tại không ghi đè thành null.

**1.2. Schema** – ĐÃ LÀM
- [x] `application/src/main/resources/db.migration/V1.2__add_header_clearing_columns.sql`: thêm cột (idempotent), index `(company_id, vendor_id|customer_id, clearing_status, block_status)` trên header và `(company_id, reference_item_id)` trên dòng.
- [ ] Flyway đang tắt ở beta/prod: thống nhất với DevOps chạy script tay (cột cũng được `ddl-auto: update` tạo, nhưng index thì không).

**1.3. Service tính toán** – ĐÃ LÀM
- [x] `service/HeaderClearingService.java`:
  - `collectAffected(cid, module, headerId)`: header của chứng từ + header các chứng từ nó tham chiếu tới.
  - `recalc(cid, uid, affected)`: tính lại toàn bộ cột ở header theo 3.3, chỉ `save` khi có thay đổi.
  - `recalcForDocumentSafely(...)`: dùng ở hook, lỗi chỉ ghi log.
  - `recalcAll(cid, uid)`: tính lại toàn bộ AP/AR theo lô 500, mỗi lô 1 transaction.
  - Cache danh sách TK công nợ theo công ty 5 phút (không gọi MD service ở mỗi hook).
- [x] Repo: `ApTransDetailsRepo` / `ArTransDetailsRepo` – `findPayableLines`, `findPendingReferenceIds`, `findReferencedItemIds`, `findHeaderIdsByItemIds`; `ApTransHeaderRepo` / `ArTransHeaderRepo` – `findActiveIdsAfter`. Số đã trả dùng lại `ClearingBalanceService.clearedAmounts`.

**1.4. Ràng buộc 1 tài khoản công nợ** – ĐÃ LÀM (code), CHƯA ĐỐI SOÁT DỮ LIỆU
- [ ] Sau backfill: thống kê hóa đơn có > 1 TK công nợ (`payable_account_id is null and payable_base_amount > 0`) để xử lý dữ liệu. Các hóa đơn này **không hiện** trong danh sách chọn thanh toán (query lọc theo `payable_account_id`).
- [x] `HeaderClearingService.validateSinglePayableAccount`, gọi trong `validateHeaderClearing` ở `create` / `update` (nháp) của AP (`vendorInvoice`, `vendorInvoicePo`) và AR (`customerInvoice`, `customerInvoiceDo`). Lỗi `invoice-must-have-single-payable-account`.

**1.5. Ghi song song (hook)** – ĐÃ LÀM
- [x] `ApTransHeaderService`: cuối `create` (gồm `createAuto`, `processCreate`, `createAndChangeStage`, treasury tạo AP), `update` (lấy chứng từ bị tham chiếu trước khi sửa), `markDelete`, `changeStage`, `finishRequest`, `createForImport`.
- [x] `ArTransHeaderService`: cuối `create`, `update`, `markDelete`, `changeStage`, `finishRequest`, `createForImport`.
- [x] Logic theo dòng (`refreshApRoot`, `blockStatus` dòng…) giữ nguyên; từ giai đoạn 2 kết quả của nó bị ghi đè bởi trạng thái header (xem 2.3).
- [x] Bổ sung: `TreasuryImportService.importAp` / `importAr` (insert JDBC → `recalcHeadersSafely`), `PosAccountingService.reverseByBillId` (đánh dấu hủy sau khi duyệt chứng từ đảo). `ImportTransactionAPService` / `ARService` đi qua `createForImport`, POS tạo AR đi qua `changeStage` – đã có hook.

**1.6. Migration dữ liệu cũ** – ĐÃ CÓ API, CHƯA CHẠY
- [x] `POST /header-clearing/recalc-missing` (header `cid`, `uid`): chỉ tính chứng từ đã duyệt còn `payable_base_amount` null – dùng để **backfill sau deploy** và khi nghi có chứng từ ghi ngoài luồng có hook. Nhanh, gọi lại nhiều lần an toàn.
- [x] `POST /header-clearing/recalc-all` (header `cid`, `uid`): tính lại **toàn bộ** chứng từ của công ty – dùng để đối soát.
- [x] `POST /header-clearing/recalc?module=AP|AR&headerId=...`: tính lại 1 chứng từ và các chứng từ nó tham chiếu tới (debug).
- [ ] Chạy `recalc-missing` cho từng công ty trên beta, đối chiếu: hóa đơn header mở nhưng mọi dòng công nợ đã đóng (và ngược lại); hóa đơn `cleared > payable`.

### Giai đoạn 2 – Chuyển luồng thanh toán – ĐÃ LÀM (code), CHƯA TEST

> **Bắt buộc khi deploy:** chạy script V1.2 rồi `POST /header-clearing/recalc-missing` cho **từng công ty** ngay sau khi deploy. Danh sách chọn thanh toán / thu tiền / hóa đơn cần thanh toán lọc theo cột ở header và **không tự tính bù**; chứng từ chưa được tính (cột null) sẽ **không hiện** cho tới khi chạy API này.

**2.1. API danh sách chọn** – ĐÃ LÀM
- [x] AP: `ApTransHeaderRepo.listOpenInvoicesByVendor` (query mới; `listByVendorIdAndType` cũ giữ lại, không dùng) + `ApTransHeaderService.listByVendorIdAndType`. Mỗi chứng từ 1 dòng: lọc `clearing_status = 1`, `block_status = 1`, `payable_account_id IN accountIds`; dòng đại diện lấy bằng `LATERAL` (dòng công nợ id nhỏ nhất); số tiền tính bằng `HeaderClearingService.signedAmounts`. Keyword tìm thêm theo diễn giải header và số hóa đơn.
- [x] AR: `ArTransHeaderRepo.listOpenInvoicesByCustomer` + `ArTransHeaderService.listByCustomerIdAndType`.
- Thiết kế ban đầu của mục này (giữ để đối chiếu):
- `ApTransHeaderService.listByVendorIdAndType`: query trên header (`clearing_status = 1`, `block_status = 1`, `trans_stage = 3`, lọc vendor/tài khoản/loại tiền/ngày/keyword/maxAmount), mỗi hóa đơn 1 dòng.
  - **Giữ nguyên contract `ApDocDTO`** (tên và ý nghĩa trường) để FE không phải sửa:

    | Trường | Giá trị mới |
    |---|---|
    | `itemId` | Dòng công nợ đại diện của hóa đơn (FE dùng làm `referenceItemId` và làm key lưới chọn, phải duy nhất) |
    | `baseAmount` / `localAmount` | Số còn lại của cả hóa đơn, **giữ dấu** như hiện tại (FE lọc `localAmount < 0`, suy `recordType` từ dấu `baseAmount`) |
    | `originalBaseAmount` / `originalLocalAmount` | Tổng công nợ của hóa đơn |
    | `accountId`, `accountCode`, `accountName` | Tài khoản công nợ của hóa đơn |
    | `description` | Diễn giải của header hóa đơn |
    | `dueDate`, `invoiceId`, `invoiceNumber`, `termId`, `baseLineDate`, `sobId`, `exchangeRate`, `fromCurrencyId` | Theo header/dòng đại diện (FE dùng để tính chiết khấu thanh toán, chênh lệch tỷ giá, lọc sổ mặc định) |
    | Các trường header khác | Giữ nguyên |

  - Có thể trả thêm `clearedBaseAmount`, `clearedLocalAmount` (FE mới dùng nếu muốn hiển thị).
  - `maxAmount` so với số còn lại (trị tuyệt đối) thay vì số tiền dòng (trước đây so số có dấu nên gần như không lọc hóa đơn ghi Có).

**2.2. Lập / sửa / xóa phiếu chi-thu** – ĐÃ LÀM
- [x] `validateHeaderClearing` trong `create` và `update` (chứng từ chưa duyệt) của AP/AR → `HeaderClearingService.validatePayments`: gộp các dòng có `referenceItemId` theo hóa đơn được tham chiếu (AP hoặc AR); hóa đơn đang bị chứng từ nháp/chờ duyệt **khác** giữ → lỗi `invoice-pending-in-other-payment`; tổng số tiền > số còn lại (sai số 0.01) → lỗi `payment-exceeds-invoice-remaining`. Bỏ qua chứng từ hủy (`cancelStatus ≠ 0`). `createForImport` không kiểm tra (dữ liệu nhập lịch sử).
- [x] `markDelete`: hook `recalc` mở khóa hóa đơn (dòng bị xóa vẫn được `findReferencedItemIds` tìm thấy).
- [x] `processCreate` (thanh toán theo đề nghị) đi qua `create` → được kiểm tra; liên kết đề nghị lưu `itemId` = dòng đại diện (2.4).

**2.3. Duyệt / từ chối / hủy** – ĐÃ LÀM (cách khác thiết kế)
- [x] Không gỡ `refreshApRoot`/`refreshArRoot` và các khối set `blockStatus` dòng gốc. Thay vào đó `HeaderClearingService.recalc` (hook ở cuối `changeStage` / `finishRequest` / `create` / `update` / `markDelete`…) **đồng bộ trạng thái header xuống mọi dòng công nợ** của chứng từ đã duyệt, ghi đè kết quả theo dòng. Ít sửa luồng cũ, kết quả cuối theo header.
- [x] `ClearingHeaderService` (module cấn trừ cũ): ngoài phạm vi (xem 3.3).

**2.4. Đề nghị thanh toán** – ĐÃ LÀM
- [x] `ApInvoicesToPayService.search`: gộp các dòng của cùng chứng từ (dòng đại diện = id nhỏ nhất), tổng / đã trả lấy từ header (chưa tính thì cộng theo dòng), liên kết đề nghị gộp theo `apHeaderId` (`ApInvoicePaymentRequestRepo.findByCompanyIdAndApHeaderIdInAndStatus`).
- [x] `validateItems` (check / lưu liên kết đề nghị): kiểm tra theo hóa đơn – hóa đơn phải đã được tính công nợ và còn mở; tổng số tiền đề nghị của các dòng cùng hóa đơn ≤ còn lại − đã đề nghị chưa thanh toán. `paidAmountAtLink` lưu số đã trả của **hóa đơn**.
- Lưu ý chuyển tiếp: liên kết cũ lưu `paidAmountAtLink` theo dòng; khi gộp theo hóa đơn, phần "đã đề nghị chưa thanh toán" của liên kết cũ có thể bị ước tính thấp hơn thực tế cho tới khi đề nghị cũ được thanh toán hoặc hủy.

**2.5. FE (`C:\sicix-v3\ui-erp-accounting`) – gần như không phải sửa nếu giữ contract ở 2.1**

Hiện trạng FE (đã đọc code):
- API được gọi qua `VendorInvoiceApi.listVendor` (`src/services/erp_ap/APVendorInvoiceService.js`) → `POST /ap-trans-header/list-by-type`. Khoảng 17 màn dùng; màn AR gọi qua service tương ứng.
- **Màn tạo dòng thanh toán/cấn trừ** từ dòng được chọn (mỗi dòng chọn → 1 dòng, `referenceItemId: item.itemId`, số tiền = |`baseAmount`|/|`localAmount`|):
  - Thanh toán NCC: `features_ap/gl_new_ui/Transaction/VendorOutgoingPaymentDetail` (+ bản `features_ap/gl/...`).
  - Thu tiền KH: `features_ar/erp_new_ui/Transaction/CustomerIncomingPaymentDetail` (+ bản `features_ar/gl/...`).
  - Cấn trừ: `PostWithClearingPopup` trong `features_ap/gl_new_ui`, `features_ap/gl`, `features_ar/erp_new_ui`, `features_ar/gl`.
- **Màn chỉ hiển thị danh sách**: `APVendorInvoice`, `APVendorInvoiceAll`, `TreasuryHeaderCreate`, `VendorInvoiceCreate`, `PostWithClearingMapping`, `VendorDownpaymentView`, `VendorOutgoingPaymentView`, `PostClearingCancel`…
- **Trả một phần**: FE không gửi số tiền nhỏ hơn số còn lại. Khi số tiền chi < tổng đã chọn, FE vẫn tạo dòng Nợ 331 bằng toàn bộ số còn lại của hóa đơn, rồi thêm 1 dòng Có 331 phần chưa trả, không tham chiếu, `clearingStatus = OPEN` (đoạn "Chênh lệch nợ có" trong `VendorOutgoingPaymentDetail/index.js`). Kết quả: hóa đơn gốc đóng; phần chưa trả thành khoản công nợ mới trên phiếu chi (đã tính trong định nghĩa 3.1). Trả một phần đúng nghĩa (cleared < payable) chỉ xảy ra ở luồng đề nghị thanh toán (`processCreate`).

Việc FE:
- [ ] Không bắt buộc sửa code. Kiểm thử lại 6 màn tạo dòng (AP/AR, UI cũ và mới) và các màn hiển thị danh sách.
- [ ] Tùy chọn: thêm cột "Tổng hóa đơn" / "Đã trả" từ `originalBaseAmount` / `originalLocalAmount` (/ `clearedBaseAmount`).
- [ ] Tùy chọn: hiển thị message lỗi mới của BE (vượt số còn lại; hóa đơn > 1 tài khoản công nợ) – đã có sẵn cơ chế hiện lỗi nghiệp vụ.
- [ ] Ngoài phạm vi: nếu muốn trả một phần đúng nghĩa thay cho "dòng còn lại" thì phải sửa logic "Chênh lệch nợ có" ở FE – thay đổi nghiệp vụ riêng.

### Giai đoạn 3 – Chuyển báo cáo – ĐÃ XONG (code), CHƯA TEST

- [x] **Tuổi nợ phải trả / phải thu – phần "trả trễ hạn"**: ngày tất toán lấy từ chứng từ trỏ (`referenceItemId`) vào từng dòng đã đóng; phiếu mới chỉ trỏ dòng đại diện nên các dòng khác của hóa đơn mất ngày trả và bị loại khỏi báo cáo. **Đã sửa**: `shareAgedPaymentByHeader` (AP) / `sharePaymentByHeader` (AR) dùng chung thông tin thanh toán của hóa đơn cho mọi dòng đã đóng.
- Tuổi nợ – phần "chưa trả": cộng số tiền của từng dòng còn mở (không trừ phần đã trả một phần) – **giữ như cũ** (hạn chế có sẵn từ trước, không do thay đổi này). Sau thay đổi, hóa đơn trả một phần có mọi dòng cùng mở nên vẫn hiện đủ số gốc như trước.
- **Dòng tiền thực tế** (`CashflowActualAmountService`) và **dự báo dòng tiền** (`Ap/ArForecastSourceProvider`): **không bị ảnh hưởng** (sửa nhận định ban đầu) – số đã trả cộng theo `sumPaidAmountByReferenceItemIds` của **mọi dòng** rồi gom theo header, nên phiếu trỏ vào dòng nào của hóa đơn thì tổng vẫn đúng. `allDetailsCleared` xét mọi dòng của chứng từ – không đổi.
- [x] **Đánh giá chênh lệch tỷ giá** (`ExRateEvaluateRepo.getEREItems`, `ExRateEvaluateService.createItem`): **không cần sửa code**. Cách tính: lấy các dòng GL trên TK đánh giá (dòng hóa đơn và dòng thanh toán, mỗi dòng GL mang `referenceItemId` = dòng AP/AR gốc; dòng thanh toán trỏ dòng hóa đơn nó trả), loại dòng có dòng gốc đã đóng, đánh giá từng dòng còn lại theo tỷ giá chứng từ của nó → kết quả là đánh giá **số dư ròng** của các khoản còn mở.
  - Hóa đơn trả đủ: mọi dòng công nợ đóng (đồng bộ từ header) → dòng hóa đơn và mọi dòng thanh toán đều bị loại – như cũ.
  - Hóa đơn chưa trả / trả một phần: mọi dòng công nợ mở → dòng hóa đơn và các dòng thanh toán (kể cả trỏ dòng đại diện) đều được giữ → đánh giá đúng số dư còn lại. Trước đây (theo dòng) phần dòng đã trả đủ bị loại cùng phiếu của nó; nay được giữ cả cặp. Nếu phiếu thanh toán ghi theo tỷ giá hóa đơn (màn thanh toán FE) thì cặp này triệt tiêu, tổng không đổi; nếu ghi theo tỷ giá ngày thanh toán (đề nghị thanh toán, `processCreate`) thì chênh lệch của cặp được đưa vào đánh giá – phản ánh đúng số dư sổ của TK công nợ.
- [x] **Đối soát trạng thái cấn trừ** (`ClearingStatusReconcileService`): sau commit gọi `recalcAll` để đồng bộ lại theo header (xem 6.1).
- [x] Đã kiểm tra, không cần sửa: sổ chi tiết công nợ phải thu (`trialBalanceDetailReport`, `V2` – dòng thanh toán lấy thông tin mặt hàng của dòng đại diện, chỉ hiển thị), màn cấn trừ / hủy cấn trừ (`ClearingHeaderRepo` – đọc `clearing_details.clearing_status` của module, xem 3.3), export cấn trừ, API `listByClearingStatus` (đọc trạng thái dòng – đã đồng bộ theo hóa đơn), `ApTransHeaderRepo.search` / `ArTransHeaderRepo.search` (chỉ trả `clearingHeaderId`, không lọc trạng thái).

- [ ] **Danh sách hóa đơn cần thanh toán** (`POST /ap-trans-header/invoices-to-pay`, `ApTransHeaderRepo.listInvoicesToPay`): đang lấy theo dòng mở (`atd.clearing_status`, `atd.block_status`) – chuyển sang header (làm cùng 2.4).

**Không cần sửa code** (đã rà toàn bộ code đọc `referenceItemId` / `clearing_status` / `block_status` / số đã trả). Các báo cáo này chỉ dùng `referenceItemId` để truy vết từ GL về dòng AP/AR gốc (lấy NCC/KH, thông tin mặt hàng), không tính số còn lại hay trạng thái thanh toán:

| Báo cáo | API | Code |
|---|---|---|
| Sổ chi tiết công nợ phải trả | `GET /ap-trans-header/trial-balance-detail` (+ export, export-grouped) | `ApTransHeaderService.trialBalanceDetailReport` |
| Sổ chi tiết công nợ phải trả theo nguyên tệ | `GET /ap-trans-header/trial-balance-detail-currency` | `ApTransHeaderService.trialBalanceCurrencyReport` |
| Sổ chi tiết công nợ phải thu theo nguyên tệ | `GET /ar-trans-header/trial-balance-detail-currency` | `ArTransHeaderService.trialBalanceDetailCurrencyReport` |
| Báo cáo thanh toán công nợ phải trả | `GET /ap-trans-header/accounts-payable-payments`, `-ver2` (+ export) | `accountsPayablePaymentsReport`, `accountsPayablePaymentsReportVer3` |
| Báo cáo thanh toán công nợ phải thu | `GET /ar-trans-header/accounts-receivable-payments`, `-ver2` (+ export) | `accountsReceivablePaymentsReport`, `accountsReceivablePaymentsReportVer3` |
| Sổ chi tiết công nợ phải trả theo mặt hàng | `GET /ap-trans-header/purchase-payable-item-detail` | `purchasePayableItemDetailReport` |
| Sổ chi tiết công nợ phải thu theo mặt hàng | `GET /ar-trans-header/sales-receivable-item-detail` | `salesReceivableItemDetailReport` |
| Bảng kê hóa đơn mua vào / bán ra | `GET /ap-trans-header/list-of-invoice-documents`, `GET /ar-trans-header/sales-invoice-list` | `listOfInvoiceDocumentsReport`, `listInvoiceReport` |
| Sổ chi tiết tài khoản | – | `ReportDetailAccountService`, `export/ReportDetailAccountServiceV2` |
| Lịch sử công nợ NCC / KH | – | `AccountVendorHistoryService`, `AccountCustomerHistoryService` |
| Báo cáo tài chính | – | `FinancialStatementReportService` (`FinancialStatementQueryRepo.findSourceDetails`) |
| Dự báo ngân quỹ (lãi vay) | – | `TreasuryForecastService` (dữ liệu treasury riêng) |
| In phiếu chi/thu, phiếu ngân quỹ | – | `print/TransHeaderPrintService`, `TreasuryPrintService` |
| Tách đối ứng GL | – | `OffsettingAccountService`, `OffsettingAccountHistoryJobService` (phiếu chi N dòng Nợ 331 + 1 dòng Có tiền vẫn đi nhánh 1–N) |

Điều kiện: dòng thanh toán vẫn ghi `referenceItemId` = dòng công nợ của hóa đơn.

Thay đổi chỉ về hiển thị (không sửa code, cần test và báo người dùng):
- Phiếu chi/thu mới có 1 dòng/hóa đơn thay vì 1 dòng/mặt hàng ⇒ các sổ chi tiết, báo cáo thanh toán và bản in phiếu hiện ít dòng thanh toán hơn; tổng tiền, số dư không đổi.
- Sổ chi tiết theo mặt hàng (AP/AR) và sổ chi tiết phải thu V2: dòng thanh toán lấy thông tin mặt hàng theo dòng đại diện của hóa đơn (trước đây mỗi dòng thanh toán gắn đúng mặt hàng của nó).

### Giai đoạn 4 – Dọn dẹp

- [ ] Bỏ đồng bộ trạng thái xuống dòng chi tiết khi mọi query đã chuyển sang header.
- [ ] Bỏ `ClearingBalanceService` (theo dòng) và các query `sumClearedByRootIds` nếu không còn dùng.

## 5. Kiểm thử

- [ ] Hóa đơn nhiều dòng hàng (cùng 1 tài khoản 331): danh sách chọn ra 1 dòng, đúng tổng.
- [ ] Trả đủ 1 lần → hóa đơn đóng, mọi dòng công nợ đóng.
- [ ] Trả nhiều lần (một phần, qua đề nghị thanh toán) → còn lại đúng sau mỗi lần; lần cuối đủ thì đóng.
- [ ] Màn thanh toán FE, số tiền chi < tổng hóa đơn → hóa đơn gốc đóng, dòng còn lại trên phiếu chi xuất hiện trong danh sách chọn với đúng số tiền; thanh toán tiếp dòng còn lại thì đóng phiếu chi đó.
- [ ] Phiếu chi vừa có dòng trả hóa đơn vừa có dòng còn lại: `payable_*` của phiếu chi chỉ tính dòng còn lại.
- [ ] Phiếu nháp → hóa đơn biến mất khỏi danh sách; xóa/từ chối phiếu → hóa đơn xuất hiện lại với số còn lại đúng.
- [ ] Hủy phiếu chi đã duyệt → hóa đơn mở lại, còn lại tăng tương ứng.
- [ ] Hóa đơn ngoại tệ, chênh lệch tỷ giá: đóng theo nguyên tệ.
- [ ] Hóa đơn có dòng âm (trả lại hàng/chiết khấu cùng tài khoản): tổng phải trả đã bù trừ.
- [ ] Cấn trừ chéo AP–AR: header cả hai bên cập nhật đúng.
- [ ] Hóa đơn cũ đã trả một phần theo dòng: sau backfill, số còn lại = tổng gốc − tổng đã trả của mọi dòng.
- [ ] Tách đối ứng GL của phiếu chi mới: Nợ 331 / Có 112 đúng, không bị `offsetStatus = 0`.
- [ ] Báo cáo tuổi nợ, dòng tiền, đánh giá tỷ giá: so số trước/sau với cùng bộ dữ liệu.
- [ ] Hóa đơn có > 1 tài khoản công nợ: bị chặn khi lưu/duyệt.

## 6. Rủi ro và lưu ý

- Dữ liệu hiện có vi phạm "1 hóa đơn – 1 tài khoản công nợ" phải xử lý trước khi bật ràng buộc và backfill.
- Flyway tắt ở beta/prod: script phải chạy tay, có kế hoạch rollback (cột mới không xóa dữ liệu cũ, logic theo dòng vẫn còn tới giai đoạn 4).
- Nếu giữ contract API (2.1) thì BE giai đoạn 2 deploy độc lập, FE không cần deploy kèm; chỉ cần test lại các màn ở 2.5.
- Chạy song song (giai đoạn 1) giúp so sánh số liệu header và theo dòng trước khi chuyển hẳn.

### 6.1. Rủi ro đã rà soát và xử lý trong code

| Rủi ro | Xử lý |
|---|---|
| 2 người cùng lúc lập phiếu trả cùng 1 hóa đơn (cả 2 qua kiểm tra) | `validatePayments` khóa ghi (`SELECT … FOR UPDATE`, theo thứ tự id) **các dòng** của hóa đơn tới hết transaction; phiếu thứ 2 chờ phiếu 1 commit rồi mới kiểm tra → báo hóa đơn đang bị giữ. Khóa dòng (không khóa header) để cùng thứ tự dòng → header với luồng duyệt phiếu khác, tránh deadlock. |
| `ApTransHeaderService.update` không có transaction → khóa vô tác dụng, sửa phiếu không nguyên tử | Thêm `@Transactional` cho `update` (giống `create`, `markDelete`). |
| Chứng từ cũ chưa được tính → biến mất khỏi danh sách thanh toán | API riêng `POST /header-clearing/recalc-missing` (không tự tính bù trong API danh sách để danh sách luôn nhanh): chỉ tính chứng từ đã duyệt có `payable_base_amount` null, theo lô 500, keyset theo id, mỗi lô transaction riêng. Chứng từ không có dòng công nợ được ghi 0 (không để null) để lần gọi sau bỏ qua. **Phải chạy sau deploy** (bước bắt buộc). |
| MD service lỗi / trả danh mục TK công nợ rỗng → mọi chứng từ bị ghi "không có công nợ" và ẩn vĩnh viễn | `requireAccounts`: danh mục rỗng thì dừng, không ghi gì. Cache không lưu kết quả rỗng. |
| `recalc-all` dừng giữa chừng khi 1 lô lỗi (xung đột version với người đang sửa) | Lô lỗi được tính lại từng chứng từ; chứng từ vẫn lỗi chỉ ghi log và đếm (`failed` trong kết quả API). Mỗi lô `REQUIRES_NEW`. |
| Hook tính lại xung đột version khi 2 phiếu cùng duyệt cho 1 hóa đơn (luồng không có transaction) | `recalcForDocumentSafely` thử lại 1 lần với dữ liệu mới khi gặp `OptimisticLockingFailureException` (chỉ khi không nằm trong transaction; trong transaction thì để lỗi đi lên như luồng cũ). |
| API đối soát cũ `POST /clearing-status/recalculate` tính lại theo từng dòng, phá trạng thái theo hóa đơn | Sau khi transaction đối soát commit (`afterCommit`), tự gọi `recalcAll` để đồng bộ lại theo header. |
| Đề nghị thanh toán: phần "đã đề nghị chưa trả" ước tính bằng `paidAmountAtLink` – sai khi hóa đơn được trả trực tiếp không qua đề nghị, lệch khi chuyển sang theo hóa đơn | Tính trực tiếp: tổng tiền các liên kết mà chứng từ thanh toán của nó **chưa được duyệt** (chưa tạo / nháp / chờ duyệt / bị xóa / hủy). `paidAmountAtLink` vẫn lưu nhưng không còn dùng để tính. |

### 6.2. Còn lại (chấp nhận / cần test)

- Query native mới (`JOIN LATERAL`, `array_agg(... ORDER BY ...)[1]`) chưa chạy trên PostgreSQL thật – test trên beta.
- Quên chạy `recalc-missing` sau deploy (hoặc có chứng từ ghi ngoài luồng có hook) thì chứng từ đó không hiện trên màn thanh toán cho tới khi chạy API.
- Khóa chỉ có tác dụng ở `create` / `update` (có transaction). `createForImport` / import treasury không kiểm tra thanh toán trùng (dữ liệu nhập lịch sử).
- `ClearingHeaderService.changeStage` (từ chối, FE không gọi) vẫn tự đổi trạng thái dòng; lần tính lại header kế tiếp sẽ ghi đè theo hóa đơn.

### 6.3. Rà soát lần 2 – chức năng / báo cáo bị ảnh hưởng (đã đối chiếu code BE và FE)

| Chức năng / báo cáo | Ảnh hưởng | Trạng thái |
|---|---|---|
| Hủy phiếu chi/thu đã duyệt (chứng từ hủy tham chiếu dòng của phiếu gốc, không tham chiếu hóa đơn) | Hook chỉ tính lại chứng từ hủy + phiếu gốc, **hóa đơn không được mở lại** → không hiện để trả lại | **Đã sửa**: `collectAffected` lần thêm 1 cấp (hủy → phiếu gốc → hóa đơn) |
| Màn thanh toán / thu tiền / cấn trừ (FE, `list-by-type`) | 1 dòng/hóa đơn | Đã làm (2.1) |
| Danh sách hóa đơn cần thanh toán, đề nghị thanh toán, tạo phiếu chi theo đề nghị | Theo hóa đơn | Đã làm (2.4) |
| Màn cấn trừ (`clearing-header` create) và Hủy cấn trừ (`search-by-*`) | Bản ghi cấn trừ 1 dòng/hóa đơn | Chỉ hiển thị (xem 3.3) |
| Treasury giải ngân tạo AP (`TreasuryHeaderService`) | AP tạo qua `create` + duyệt qua `finishRequest` → được kiểm tra và hook | Không cần sửa |
| Đánh giá chênh lệch tỷ giá (`ExRateEvaluateService.createItem`) | Loại khoản theo trạng thái dòng gốc – nay cả hóa đơn cùng trạng thái; vẫn đánh giá đúng số dư ròng của khoản còn mở (xem giai đoạn 3) | **Không cần sửa** |
| Tuổi nợ AP/AR – phần trả trễ hạn (`listAgedTrialBalance`, `loadAgedPaymentInfo` / `loadPaymentInfo`) | Ngày trả lấy theo `referenceItemId` từng dòng → chỉ dòng đại diện có ngày trả, các dòng khác bị loại | **Đã sửa** (dùng chung theo hóa đơn) |
| Dòng tiền thực tế / dự báo (`CashflowActualAmountService`, `Ap/ArForecastSourceProvider`) | Số đã trả cộng theo mọi dòng rồi gom theo header | **Không ảnh hưởng** |
| API `ap/ar-trans-details/list-by-clearing-status`, `ClearingStatusReconcileService` | Đọc trạng thái dòng – nay đồng bộ theo hóa đơn | Không cần sửa (đối soát đã gọi `recalcAll` sau commit) |
| Sổ chi tiết công nợ, báo cáo thanh toán công nợ, sổ theo mặt hàng, bảng kê hóa đơn, GL, tách đối ứng, in phiếu | Chỉ truy vết / ít dòng thanh toán hơn | Không cần sửa (xem 3.2 bảng "Không cần sửa code") |
| Các query còn lọc `block_status`/`clearing_status` dòng nhưng **không có nơi gọi** (`findAllBy…AndBlockStatusAndClearingStatus…`, `findByCompanyIdAndAccountId…AndClearingStatus`) | – | Không ảnh hưởng |

### 6.4. Rà soát lần 3 – cách hiểu `reference_item_id` (lỗi PKT-202611-000041)

Đã thống kê trên DB beta (`spp`, `sph`) và dev (`nspace`): `reference_item_id` của dòng AP/AR có thể là null, chính `id`, dòng AP/AR khác (thanh toán / cấn trừ / huỷ, kể cả chéo AP↔AR), hoặc **id ngoài AP/AR** (dòng nhập/xuất kho SCM, `treasury_details`, giao dịch POS, ...) – loại cuối rất phổ biến, cả trên hoá đơn, phiếu chi/thu và chứng từ huỷ. Không có dòng tham chiếu dòng khác của cùng chứng từ.

| Lỗi | Sửa |
|---|---|
| Hoá đơn tạo từ SCM bị ghi 0 / không hiện trong `list-by-type` (coi tham chiếu SCM là "đang trả hoá đơn khác") | Dòng chỉ là dòng thanh toán khi `reference_item_id` trỏ tới dòng `ap_trans_details`/`ar_trans_details` có thật: `findPayableLines`, query danh sách AP/AR, `listInvoicesToPay`, `validateSinglePayableAccount` |
| Duyệt huỷ hoá đơn SCM không đóng hoá đơn gốc (dòng chứng từ huỷ tham chiếu SCM nên không lần ra chứng từ gốc) | `collectAffected` lấy thêm chứng từ gốc theo `rootDocumentNumber` + kỳ (AP và AR), giống luồng duyệt huỷ |
| Chứng từ có nhiều TK công nợ (dữ liệu cũ, phiếu chi/thu) có `payable_account_id` null nên bị ẩn khỏi danh sách | Danh sách chấp nhận `payable_account_id` null, dòng đại diện lấy trong `accountIds` |
| Lưới an toàn | Danh sách loại chứng từ `cancel_status` 1/2; `compute` chỉ coi 1/2 là huỷ (3 – điều chỉnh vẫn là chứng từ thường) |

Sau khi deploy bản sửa: gọi `POST /header-clearing/recalc-all` (không dùng `recalc-missing` – chứng từ bị ghi 0 không còn `payable_base_amount IS NULL`).
