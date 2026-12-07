-- Migration: phiếu chi / giấy báo nợ sinh tự động từ chứng từ bên ngoài (đề nghị tạm ứng nội bộ eoffice)
-- Dialect: PostgreSQL. Idempotent; tương thích môi trường đã có cột do ddl-auto update.
-- source_type = 'ADVANCE_INTERNAL', source_id = id advance_payment bên eoffice.
-- Unique index chặn sinh trùng khi 2 request chạy đồng thời (xoá phiếu là xoá hẳn nên sinh lại được).

ALTER TABLE treasury_payment ADD COLUMN IF NOT EXISTS source_type varchar(255);
ALTER TABLE treasury_payment ADD COLUMN IF NOT EXISTS source_id   bigint;

CREATE UNIQUE INDEX IF NOT EXISTS uk_treasury_payment_source
    ON treasury_payment (company_id, source_type, source_id)
    WHERE source_id IS NOT NULL;
