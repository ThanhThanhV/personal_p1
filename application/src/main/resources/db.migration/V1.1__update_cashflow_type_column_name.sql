-- Migration: Chuẩn hóa cash_flow_type_id -> cashflow_type_id cho các bảng Treasury
-- Dialect: PostgreSQL
-- Tương thích cả dev (đã có cả 2 cột do ddl-auto update) và beta (chỉ mới có cột cũ)

DO $$
DECLARE
    t text;
    tables text[] := ARRAY[
        'treasury_header',
        'treasury_payment',
        'treasury_profile',
        'treasury_transaction'
    ];
    has_old boolean;
    has_new boolean;
    migrated_count bigint;
BEGIN
    SET LOCAL lock_timeout = '10s';
    SET LOCAL search_path = erp_accounting_service_v2, public;

    FOREACH t IN ARRAY tables LOOP
        SELECT
            EXISTS (SELECT 1 FROM information_schema.columns
                    WHERE table_schema = current_schema()
                      AND table_name = t AND column_name = 'cash_flow_type_id'),
            EXISTS (SELECT 1 FROM information_schema.columns
                    WHERE table_schema = current_schema()
                      AND table_name = t AND column_name = 'cashflow_type_id')
        INTO has_old, has_new;

        IF has_old AND has_new THEN
            -- Trường hợp 1 (môi trường Dev): Hibernate ddl-auto đã tự tạo cột mới cashflow_type_id nhưng dữ liệu đang nằm ở cột cũ cash_flow_type_id
            EXECUTE format('UPDATE %I SET cashflow_type_id = cash_flow_type_id WHERE cashflow_type_id IS NULL AND cash_flow_type_id IS NOT NULL', t);
            GET DIAGNOSTICS migrated_count = ROW_COUNT;
            RAISE NOTICE 'Table %: Copied % rows from cash_flow_type_id to cashflow_type_id', t, migrated_count;

            -- Xóa cột cũ cash_flow_type_id
            EXECUTE format('ALTER TABLE %I DROP COLUMN cash_flow_type_id', t);
            RAISE NOTICE 'Table %: Dropped old column cash_flow_type_id', t;

        ELSIF has_old THEN
            -- Trường hợp 2 (môi trường Beta chưa chạy ddl): Chỉ có cột cũ -> Rename trực tiếp sang tên mới
            EXECUTE format('ALTER TABLE %I RENAME COLUMN cash_flow_type_id TO cashflow_type_id', t);
            RAISE NOTICE 'Table %: Renamed column cash_flow_type_id TO cashflow_type_id', t;

        ELSIF has_new THEN
            -- Trường hợp 3: Đã migration xong, chỉ còn cột mới
            RAISE NOTICE 'Table %: Skip, already has cashflow_type_id only', t;

        ELSE
            RAISE NOTICE 'Table %: Not found or has neither column, skipping', t;
        END IF;
    END LOOP;
END $$;
