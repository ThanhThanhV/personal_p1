-- Migration: Thanh toán / thu tiền theo hoá đơn - quản lý công nợ ở cấp header (giai đoạn 1)
-- Dialect: PostgreSQL. Schema mặc định theo flyway.schemas (erp_accounting_service_v2).
-- Idempotent: chạy lại nhiều lần không lỗi; tương thích môi trường đã có cột do ddl-auto update.
-- Xem docs/thanh-toan-theo-hoa-don.md.
--
-- Giá trị các cột KHÔNG điền bằng SQL: sau khi chạy script, gọi API tính lại
--   POST /header-clearing/recalc-missing   (header: cid, uid) - cho từng công ty
-- để HeaderClearingService tính từ dữ liệu dòng (cần danh sách tài khoản công nợ từ MD service).

ALTER TABLE ap_trans_header ADD COLUMN IF NOT EXISTS payable_account_id   bigint;
ALTER TABLE ap_trans_header ADD COLUMN IF NOT EXISTS payable_base_amount  numeric;
ALTER TABLE ap_trans_header ADD COLUMN IF NOT EXISTS payable_local_amount numeric;
ALTER TABLE ap_trans_header ADD COLUMN IF NOT EXISTS cleared_base_amount  numeric;
ALTER TABLE ap_trans_header ADD COLUMN IF NOT EXISTS cleared_local_amount numeric;
ALTER TABLE ap_trans_header ADD COLUMN IF NOT EXISTS clearing_status      integer;
ALTER TABLE ap_trans_header ADD COLUMN IF NOT EXISTS block_status         integer;

ALTER TABLE ar_trans_header ADD COLUMN IF NOT EXISTS payable_account_id   bigint;
ALTER TABLE ar_trans_header ADD COLUMN IF NOT EXISTS payable_base_amount  numeric;
ALTER TABLE ar_trans_header ADD COLUMN IF NOT EXISTS payable_local_amount numeric;
ALTER TABLE ar_trans_header ADD COLUMN IF NOT EXISTS cleared_base_amount  numeric;
ALTER TABLE ar_trans_header ADD COLUMN IF NOT EXISTS cleared_local_amount numeric;
ALTER TABLE ar_trans_header ADD COLUMN IF NOT EXISTS clearing_status      integer;
ALTER TABLE ar_trans_header ADD COLUMN IF NOT EXISTS block_status         integer;

-- Danh sách chọn thanh toán / thu tiền (giai đoạn 2) lọc theo các cột này
CREATE INDEX IF NOT EXISTS idx_ap_trans_header_open_item
    ON ap_trans_header (company_id, vendor_id, clearing_status, block_status);
CREATE INDEX IF NOT EXISTS idx_ar_trans_header_open_item
    ON ar_trans_header (company_id, customer_id, clearing_status, block_status);

-- Tính số đã trả / trạng thái khoá: tìm các dòng tham chiếu tới dòng công nợ của hoá đơn
CREATE INDEX IF NOT EXISTS idx_ap_trans_details_reference_item
    ON ap_trans_details (company_id, reference_item_id);
CREATE INDEX IF NOT EXISTS idx_ar_trans_details_reference_item
    ON ar_trans_details (company_id, reference_item_id);
