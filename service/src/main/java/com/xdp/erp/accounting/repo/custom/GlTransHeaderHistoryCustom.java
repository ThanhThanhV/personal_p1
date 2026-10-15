package com.xdp.erp.accounting.repo.custom;

import com.xdp.erp.accounting.model.*;
import com.xdp.fm.sdk.utils.Constants;
import com.xdp.fm.sdk.utils.StringUtils;
import jakarta.persistence.EntityManager;
import org.hibernate.Session;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public class GlTransHeaderHistoryCustom implements RunningImportRepo {
    @Value("${dbschema:erp_accounting_service_v2}")
    private String dbSchema;

    public String getDBSchema() {
        return dbSchema;
    }

    private final EntityManager entityManager;

    public GlTransHeaderHistoryCustom(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    public Session currentSession() {
        return entityManager.unwrap(Session.class);
    }

    private static Timestamp toTimestamp(Instant instant) {
        return instant != null ? Timestamp.from(instant) : null;
    }

    public String insertCoElementSql() {
        StringBuilder sql = new StringBuilder();

        sql.append("INSERT INTO ")
                .append(getDBSchema())
                .append(".co_element ( \n")
                .append("company_id, create_by, create_date, modified_date, status, update_by, version, \n")
                .append("id, transaction_item_id, transaction_header_id, account_id, record_type, \n")
                .append("original_amount, local_amount, description, \n")
                .append("segment01, segment02, segment03, segment04, segment05, \n")
                .append("segment06, segment07, segment08, segment09, segment10, \n")
                .append("activity_center_id, item_id, controlling_area_id, secondary_cost_element_id \n")
                .append(") VALUES ( \n")
                .append(StringUtils.generateSymbolByQuantity(29, "?"))
                .append(" )");

        return sql.toString();
    }

    public String insertCoElementDetailSql() {
        StringBuilder sql = new StringBuilder();

        sql.append("INSERT INTO ")
                .append(getDBSchema())
                .append(".co_element_detail ( \n")
                .append("company_id, create_by, create_date, modified_date, status, update_by, version, \n")
                .append("id, transaction_item_id, transaction_header_id, co_element_id, \n")
                .append("segment_id, segment_value_id, segment_value_name, type \n")
                .append(") VALUES ( \n")
                .append(StringUtils.generateSymbolByQuantity(15, "?"))
                .append(" )");

        return sql.toString();
    }

    public String insertGlTransHeaderSql() {
        StringBuilder sql = new StringBuilder();
        sql.append("INSERT INTO ")
                .append(getDBSchema())
                .append(".gl_trans_header ( \n")
                .append("company_id, create_by, create_date, modified_date, status, update_by, version, \n")
                .append("id, transaction_type_id, document_type_id, currency_id, exchange_rate_id, exchange_rate, \n")
                .append("description, document_number, reference_document, doc_date, posting_date, \n")
                .append("sob_id, period_id, transaction_stage, edit_from_id, sale_person_id, \n")
                .append("posting_type, func_type, func_id, approved_by, approved_date, \n")
                .append("module_id, fiscal_year_id, payment_method, print_format_number, print_format_id, \n")
                .append("tax_id, tax_cal, name_partner, address, cancel_status, cancel_from_id, type, valid \n")
                .append(") VALUES ( \n")
                .append(StringUtils.generateSymbolByQuantity(41, "?"))
                .append(" )");
        return sql.toString();
    }

    public String updateGlTransHeaderSql() {
        String sql = """
                UPDATE {db_schema}.gl_trans_header SET
                update_by = ?, modified_date = ?, version = ?, status = ?, 
                transaction_type_id = ?, document_type_id = ?, currency_id = ?, exchange_rate_id = ?, exchange_rate = ?, 
                description = ?, document_number = ?, reference_document = ?, doc_date = ?, posting_date = ?, 
                sob_id = ?, period_id = ?, transaction_stage = ?, edit_from_id = ?, sale_person_id = ?, 
                posting_type = ?, func_type = ?, func_id = ?, approved_by = ?, approved_date = ?, 
                module_id = ?, fiscal_year_id = ?, payment_method = ?, print_format_number = ?, print_format_id = ?, 
                tax_id = ?, tax_cal = ?, name_partner = ?, address = ?, cancel_status = ?, cancel_from_id = ?
                WHERE company_id = ? AND id = ?
                """;

        return sql.replace("{db_schema}", getDBSchema());
    }

    public String insertFaTransHeaderSql() {
        StringBuilder sql = new StringBuilder();

        sql.append("INSERT INTO ")
                .append(getDBSchema())
                .append(".fa_trans_header ( \n")
                .append("company_id, create_by, create_date, modified_date, status, update_by, version, \n")
                .append("id, period_id, currency_id, exchange_rate, transaction_stage, module_id, \n")
                .append("description, document_number, reference_document, posting_type, edit_from_id, \n")
                .append("doc_date, posting_date, sob_id, transaction_type_id, func_type, document_type_id, \n")
                .append("asset_id, asset_group_id, new_asset_group_id, sale_person_id, \n")
                .append("approved_by, approved_date, fiscal_year_id, print_format_number, \n")
                .append("cancel_status, cancel_from_id, start_depr_date, positive, id_from, \n")
                .append("ref_export_etc, transaction_amount, type \n")
                .append(") VALUES ( \n")
                .append(StringUtils.generateSymbolByQuantity(40, "?"))
                .append(" )");

        return sql.toString();
    }

    public String insertFaTransDetailSql() {
        StringBuilder sql = new StringBuilder();

        sql.append("INSERT INTO ")
                .append(getDBSchema())
                .append(".fa_trans_details ( \n")
                .append("company_id, create_by, create_date, modified_date, status, update_by, version, \n")
                .append("id, fa_trans_header_id, asset_id, account_id, record_type, \n")
                .append("transaction_amount, local_amount, description, is_auto, index_item \n")
                .append(") VALUES ( \n")
                .append(StringUtils.generateSymbolByQuantity(17, "?"))
                .append(" )");

        return sql.toString();
    }




    public String insertGlTransDetailSql() {
        StringBuilder sql = new StringBuilder();

        sql.append("INSERT INTO ")
                .append(getDBSchema())
                .append(".gl_trans_details ( \n")
                .append("company_id, create_by, create_date, modified_date, status, update_by, version, \n")
                .append("id, gl_trans_header_id, account_id, record_type, transaction_amount, local_amount, \n")
                .append("description, reference_item_id, tax_id, old_id, is_tax \n")
                .append(") VALUES ( \n")
                .append(StringUtils.generateSymbolByQuantity(18, "?"))
                .append(" )");

        return sql.toString();
    }

    public String updateGlTransDetailSql() {
        String sql = """
                UPDATE {db_schema}.gl_trans_details SET
                update_by = ?, modified_date = ?, version = ?, status = ?,
                gl_trans_header_id = ?, account_id = ?, record_type = ?,
                transaction_amount = ?, local_amount = ?, description = ?,
                reference_item_id = ?, tax_id = ?, old_id = ?, is_tax = ?
                WHERE company_id = ? AND id = ?
                """;

        return sql.replace("{db_schema}", getDBSchema());
    }

    public String insertArTransHeaderSql() {
        StringBuilder sql = new StringBuilder();
        sql.append("INSERT INTO ")
                .append(getDBSchema())
                .append(".ar_trans_header ( \n")
                .append("company_id, create_by, create_date, modified_date, status, update_by, version, \n")
                .append("id, transaction_type_id, document_type_id, from_currency_id, exchange_rate_id, exchange_rate, \n")
                .append("description, document_number, reference_document, doc_date, posting_date, \n")
                .append("sob_id, period_id, sale_person_id, \n")
                .append("posting_type, approved_by, approved_date, \n")
                .append("module_id, fiscal_year_id, payment_method, print_format_number, print_format_id, \n")
                .append("tax_id, tax_cal, cancel_status, ar_doc_type, type, trans_stage, customer_id, base_line_date, term_id, internal_unit, internal_transaction, due_date \n")
                .append(") VALUES ( \n")
                .append(StringUtils.generateSymbolByQuantity(41, "?"))
                .append(" )");
        return sql.toString();
    }

    public String insertArTransDetailSql() {
        StringBuilder sql = new StringBuilder();

        sql.append("INSERT INTO ")
                .append(getDBSchema())
                .append(".ar_trans_details ( \n")
                .append("company_id, create_by, create_date, modified_date, status, update_by, version, \n")
                .append("id, ar_trans_header_id, account_id, record_type, base_amount, local_amount, \n")
                .append("description, reference_item_id, tax_id, is_tax, invoice_id, vendor_id, customer_id \n")
                .append(") VALUES ( \n")
                .append(StringUtils.generateSymbolByQuantity(20, "?"))
                .append(" )");

        return sql.toString();
    }

    public String insertApTransHeaderSql() {
        StringBuilder sql = new StringBuilder();
        sql.append("INSERT INTO ")
                .append(getDBSchema())
                .append(".ap_trans_header ( \n")
                .append("company_id, create_by, create_date, modified_date, status, update_by, version, \n")
                .append("id, transaction_type_id, document_type_id, from_currency_id, exchange_rate_id, exchange_rate, \n")
                .append("description, document_number, reference_document, doc_date, posting_date, \n")
                .append("sob_id, period_id, sale_person_id, \n")
                .append("posting_type, \n")
                .append("module_id, fiscal_year_id, payment_method, print_format_number, print_format_id, \n")
                .append("tax_cal, cancel_status, ap_doc_type, vendor_id, trans_stage, term_id, internal_unit, internal_transaction, base_line_date, due_date, type \n")
                .append(") VALUES ( \n")
                .append(StringUtils.generateSymbolByQuantity(38, "?"))
                .append(" )");
        return sql.toString();
    }

    public String insertApTransDetailSql() {
        StringBuilder sql = new StringBuilder();

        sql.append("INSERT INTO ")
                .append(getDBSchema())
                .append(".ap_trans_details ( \n")
                .append("company_id, create_by, create_date, modified_date, status, update_by, version, \n")
                .append("id, ap_trans_header_id, account_id, record_type, base_amount, local_amount, \n")
                .append("description, reference_item_id, tax_id, is_tax, invoice_id, vendor_id  \n")
                .append(") VALUES ( \n")
                .append(StringUtils.generateSymbolByQuantity(19, "?"))
                .append(" )");

        return sql.toString();
    }

    public String insertPrePaymentSql() {
        StringBuilder sql = new StringBuilder();

        sql.append("INSERT INTO ")
                .append(getDBSchema())
                .append(".pre_payment ( \n")
                .append("company_id, create_by, create_date, modified_date, status, update_by, version, \n")
                .append("id, prepayment_code, prepayment_name, prepayment_type, transaction_type_id, document_type_id, \n")
                .append("start_date, end_date, currency_id, prepayment_sumamt, description, \n")
                .append("prepayment_method, prepayment_acct, reference_id, record_type, \n")
                .append("controlling_area_id, activity_center_object_id, coa_id, sob_id, \n")
                .append("allow_status, num_period, action_allo \n")
                .append(") VALUES ( \n")
                .append(StringUtils.generateSymbolByQuantity(29, "?"))
                .append(" )");

        return sql.toString();
    }

    public String insertPrePaymentSettingSql() {
        StringBuilder sql = new StringBuilder();

        sql.append("INSERT INTO ")
                .append(getDBSchema())
                .append(".pre_payment_setting ( \n")
                .append("company_id, create_by, create_date, modified_date, status, update_by, version, \n")
                .append("id, prepayment_id, rate_received, amt_received, acct_received, days_allotted \n")
                .append(") VALUES ( \n")
                .append(StringUtils.generateSymbolByQuantity(13, "?"))
                .append(" )");

        return sql.toString();
    }

    public String insertPrePaymentAlloSql() {
        StringBuilder sql = new StringBuilder();

        sql.append("INSERT INTO ")
                .append(getDBSchema())
                .append(".pre_payment_allo ( \n")
                .append("company_id, create_by, create_date, modified_date, status, update_by, version, \n")
                .append("id, prepayment_setting_id, activity_center_object_id, controlling_area_id \n")
                .append(") VALUES ( \n")
                .append(StringUtils.generateSymbolByQuantity(11, "?"))
                .append(" )");

        return sql.toString();
    }

    @Override
    public List<GlTransHeader> insertOrUpdateGlTrans(Long cid, String uid, List<GlTransHeader> dtos) {
        Session session = currentSession();
        session.doWork(connection -> {
            PreparedStatement preparedStatementInsert = connection.prepareStatement(insertGlTransHeaderSql());
            PreparedStatement preparedStatementUpdate = connection.prepareStatement(updateGlTransHeaderSql());
            int count = 0;
            int batchSize = 3500;
            for (GlTransHeader dto : dtos) {
                PreparedStatement preparedStatement = preparedStatementInsert;
                Timestamp createdAt = new Timestamp(System.currentTimeMillis());
                Timestamp updatedAt = new Timestamp(createdAt.getTime() + 1);
                preparedStatement.setObject(1, cid);
                preparedStatement.setObject(2, uid);
                preparedStatement.setObject(3, createdAt);
                preparedStatement.setObject(4, updatedAt);
                preparedStatement.setObject(5, Optional.ofNullable(dto.getStatus()).orElse(Constants.ENTITY_ACTIVE));
                preparedStatement.setObject(6, uid);
                preparedStatement.setObject(7, 0);
                preparedStatement.setObject(8, dto.getId());
                preparedStatement.setObject(9, dto.getTransactionTypeId());
                preparedStatement.setObject(10, dto.getDocumentTypeId());
                preparedStatement.setObject(11, dto.getCurrencyId());
                preparedStatement.setObject(12, dto.getExchangeRateId());
                preparedStatement.setObject(13, dto.getExchangeRate());
                preparedStatement.setObject(14, dto.getDescription());
                preparedStatement.setObject(15, dto.getDocumentNumber());
                preparedStatement.setObject(16, dto.getReferenceDocument());
                preparedStatement.setObject(17, toTimestamp(dto.getDocDate()));
                preparedStatement.setObject(18, toTimestamp(dto.getPostingDate()));
                preparedStatement.setObject(19, dto.getSobId());
                preparedStatement.setObject(20, dto.getPeriodId());
                preparedStatement.setObject(21, dto.getTransactionStage());
                preparedStatement.setObject(22, dto.getEditFromId());
                preparedStatement.setObject(23, dto.getSalePersonId());
                preparedStatement.setObject(24, dto.getPostingType());
                preparedStatement.setObject(25, dto.getFuncType());
                preparedStatement.setObject(26, dto.getFuncId());
                preparedStatement.setObject(27, dto.getApprovedBy());
                preparedStatement.setObject(28, toTimestamp(dto.getApprovedDate()));
                preparedStatement.setObject(29, dto.getModuleId());
                preparedStatement.setObject(30, dto.getFiscalYearId());
                preparedStatement.setObject(31, dto.getPaymentMethod());
                preparedStatement.setObject(32, dto.getPrintFormatNumber());
                preparedStatement.setObject(33, dto.getPrintFormatId());
                preparedStatement.setObject(34, dto.getTaxId());
                preparedStatement.setObject(35, dto.getTaxCal());
                preparedStatement.setObject(36, dto.getNamePartner());
                preparedStatement.setObject(37, dto.getAddress());
                preparedStatement.setObject(38, dto.getCancelStatus());
                preparedStatement.setObject(39, dto.getCancelFromId());
                preparedStatement.setObject(40, dto.getType());
                preparedStatement.setObject(41, dto.getValid());
                preparedStatement.addBatch();
                if (count % batchSize == count || (count + 1) == dtos.size()) {
                    preparedStatement.executeBatch();
                    preparedStatement.clearBatch();
                }
                count++;
            }
        });
        return dtos;
    }

    @Override
    public List<GlTransDetails> insertOrUpdateGlTransDetails(Long cid, String uid, List<GlTransDetails> dtos) {
        Session session = currentSession();
        session.doWork(connection -> {
            PreparedStatement preparedStatementInsert = connection.prepareStatement(insertGlTransDetailSql());
            PreparedStatement preparedStatementUpdate = connection.prepareStatement(updateGlTransDetailSql());
            int count = 0;
            int batchSize = 3500;
            for (GlTransDetails dto : dtos) {
                PreparedStatement preparedStatement = preparedStatementInsert;
                Timestamp createdAt = new Timestamp(System.currentTimeMillis());
                Timestamp updatedAt = new Timestamp(createdAt.getTime() + 1);
                preparedStatement.setObject(1, cid);
                preparedStatement.setObject(2, uid);
                preparedStatement.setObject(3, createdAt);
                preparedStatement.setObject(4, updatedAt);
                preparedStatement.setObject(5, Optional.ofNullable(dto.getStatus()).orElse(Constants.ENTITY_ACTIVE));
                preparedStatement.setObject(6, uid);
                preparedStatement.setObject(7, 0);
                preparedStatement.setObject(8, dto.getId());
                preparedStatement.setObject(9, dto.getGlTransHeaderId());
                preparedStatement.setObject(10, dto.getAccountId());
                preparedStatement.setObject(11, dto.getRecordType());
                preparedStatement.setObject(12, dto.getTransactionAmount());
                preparedStatement.setObject(13, dto.getLocalAmount());
                preparedStatement.setObject(14, dto.getDescription());
                preparedStatement.setObject(15, dto.getReferenceItemId());
                preparedStatement.setObject(16, dto.getTaxId());
                preparedStatement.setObject(17, dto.getOldId());
                preparedStatement.setObject(18, dto.getIsTax());
                preparedStatement.addBatch();
                if (count % batchSize == count || (count + 1) == dtos.size()) {
                    preparedStatement.executeBatch();
                    preparedStatement.clearBatch();
                }
                count++;
            }
        });
        return dtos;
    }
    @Override
    public List<CoElement> insertOrUpdateCoElement(Long cid, String uid, List<CoElement> dtos) {
        Session session = currentSession();
        session.doWork(connection -> {
            PreparedStatement preparedStatementInsert = connection.prepareStatement(insertCoElementSql());
            int count = 0;
            int batchSize = 3500;
            for (CoElement dto : dtos) {
                PreparedStatement preparedStatement = preparedStatementInsert;
                Timestamp createdAt = new Timestamp(System.currentTimeMillis());
                Timestamp updatedAt = new Timestamp(createdAt.getTime() + 1);
                preparedStatement.setObject(1, cid);
                preparedStatement.setObject(2, uid);
                preparedStatement.setObject(3, createdAt);
                preparedStatement.setObject(4, updatedAt);
                preparedStatement.setObject(5, Optional.ofNullable(dto.getStatus()).orElse(Constants.ENTITY_ACTIVE));
                preparedStatement.setObject(6, uid);
                preparedStatement.setObject(7, 0);
                preparedStatement.setObject(8, dto.getId());
                preparedStatement.setObject(9, dto.getTransactionItemId());
                preparedStatement.setObject(10, dto.getTransactionHeaderId());
                preparedStatement.setObject(11, dto.getAccountId());
                preparedStatement.setObject(12, dto.getRecordType());
                preparedStatement.setObject(13, dto.getOriginalAmount());
                preparedStatement.setObject(14, dto.getLocalAmount());
                preparedStatement.setObject(15, dto.getDescription());
                preparedStatement.setObject(16, dto.getSegment01());
                preparedStatement.setObject(17, dto.getSegment02());
                preparedStatement.setObject(18, dto.getSegment03());
                preparedStatement.setObject(19, dto.getSegment04());
                preparedStatement.setObject(20, dto.getSegment05());
                preparedStatement.setObject(21, dto.getSegment06());
                preparedStatement.setObject(22, dto.getSegment07());
                preparedStatement.setObject(23, dto.getSegment08());
                preparedStatement.setObject(24, dto.getSegment09());
                preparedStatement.setObject(25, dto.getSegment10());
                preparedStatement.setObject(26, dto.getActivityCenterId());
                preparedStatement.setObject(27, dto.getItemId());
                preparedStatement.setObject(28, dto.getControllingAreaId());
                preparedStatement.setObject(29, dto.getSecondaryCostElementId());
                preparedStatement.addBatch();
                if (count % batchSize == count || (count + 1) == dtos.size()) {
                    preparedStatement.executeBatch();
                    preparedStatement.clearBatch();
                }
                count++;
            }
        });
        return dtos;
    }

    @Override
    public List<CoElementDetail> insertOrUpdateCoElementDetail(Long cid, String uid, List<CoElementDetail> dtos) {
        Session session = currentSession();
        session.doWork(connection -> {
            PreparedStatement preparedStatementInsert = connection.prepareStatement(insertCoElementDetailSql());
            int count = 0;
            int batchSize = 3500;
            for (CoElementDetail dto : dtos) {
                PreparedStatement preparedStatement = preparedStatementInsert;
                Timestamp createdAt = new Timestamp(System.currentTimeMillis());
                Timestamp updatedAt = new Timestamp(createdAt.getTime() + 1);
                preparedStatement.setObject(1, cid);
                preparedStatement.setObject(2, uid);
                preparedStatement.setObject(3, createdAt);
                preparedStatement.setObject(4, updatedAt);
                preparedStatement.setObject(5, Optional.ofNullable(dto.getStatus()).orElse(Constants.ENTITY_ACTIVE));
                preparedStatement.setObject(6, uid);
                preparedStatement.setObject(7, 0);
                preparedStatement.setObject(8, dto.getId());
                preparedStatement.setObject(9, dto.getTransactionItemId());
                preparedStatement.setObject(10, dto.getTransactionHeaderId());
                preparedStatement.setObject(11, dto.getCoElementId());
                preparedStatement.setObject(12, dto.getSegmentId());
                preparedStatement.setObject(13, dto.getSegmentValueId());
                preparedStatement.setObject(14, dto.getSegmentValueName());
                preparedStatement.setObject(15, dto.getType());
                preparedStatement.addBatch();
                if (count % batchSize == count || (count + 1) == dtos.size()) {
                    preparedStatement.executeBatch();
                    preparedStatement.clearBatch();
                }
                count++;
            }
        });
        return dtos;
    }

    @Override
    public List<FaTransHeader> insertOrUpdateFaTrans(Long cid, String uid, List<FaTransHeader> dtos) {
        Session session = currentSession();
        session.doWork(connection -> {
            PreparedStatement preparedStatementInsert = connection.prepareStatement(insertFaTransHeaderSql());
            int count = 0;
            int batchSize = 3500;
            for (FaTransHeader dto : dtos) {
                PreparedStatement preparedStatement = preparedStatementInsert;
                Timestamp createdAt = new Timestamp(System.currentTimeMillis());
                Timestamp updatedAt = new Timestamp(createdAt.getTime() + 1);
                preparedStatement.setObject(1, cid);
                preparedStatement.setObject(2, uid);
                preparedStatement.setObject(3, createdAt);
                preparedStatement.setObject(4, updatedAt);
                preparedStatement.setObject(5, Optional.ofNullable(dto.getStatus()).orElse(Constants.ENTITY_ACTIVE));
                preparedStatement.setObject(6, uid);
                preparedStatement.setObject(7, 0);
                preparedStatement.setObject(8, dto.getId());
                preparedStatement.setObject(9, dto.getPeriodId());
                preparedStatement.setObject(10, dto.getCurrencyId());
                preparedStatement.setObject(11, dto.getExchangeRate());
                preparedStatement.setObject(12, dto.getTransactionStage());
                preparedStatement.setObject(13, dto.getModuleId());
                preparedStatement.setObject(14, dto.getDescription());
                preparedStatement.setObject(15, dto.getDocumentNumber());
                preparedStatement.setObject(16, dto.getReferenceDocument());
                preparedStatement.setObject(17, dto.getPostingType());
                preparedStatement.setObject(18, dto.getEditFromId());
                preparedStatement.setObject(19, toTimestamp(dto.getDocDate()));
                preparedStatement.setObject(20, toTimestamp(dto.getPostingDate()));
                preparedStatement.setObject(21, dto.getSobId());
                preparedStatement.setObject(22, dto.getTransactionTypeId());
                preparedStatement.setObject(23, dto.getFuncType());
                preparedStatement.setObject(24, dto.getDocumentTypeId());
                preparedStatement.setObject(25, dto.getAssetId());
                preparedStatement.setObject(26, dto.getAssetGroupId());
                preparedStatement.setObject(27, dto.getNewAssetGroupId());
                preparedStatement.setObject(28, dto.getSalePersonId());
                preparedStatement.setObject(29, dto.getApprovedBy());
                preparedStatement.setObject(30, toTimestamp(dto.getApprovedDate()));
                preparedStatement.setObject(31, dto.getFiscalYearId());
                preparedStatement.setObject(32, dto.getPrintFormatNumber());
                preparedStatement.setObject(33, dto.getCancelStatus());
                preparedStatement.setObject(34, dto.getCancelFromId());
                preparedStatement.setObject(35, toTimestamp(dto.getStartDeprDate()));
                preparedStatement.setObject(36, dto.getPositive());
                preparedStatement.setObject(37, dto.getIdFrom());
                preparedStatement.setObject(38, dto.getRefExportEtc());
                preparedStatement.setObject(39, dto.getTransactionAmount());
                preparedStatement.setObject(40, dto.getType());
                preparedStatement.addBatch();
                if (count % batchSize == count || (count + 1) == dtos.size()) {
                    preparedStatement.executeBatch();
                    preparedStatement.clearBatch();
                }
                count++;
            }

        });
        return dtos;
    }

    @Override
    public List<FaTransDetails> insertOrUpdateFaTransDetails(Long cid, String uid, List<FaTransDetails> dtos) {
        Session session = currentSession();
        session.doWork(connection -> {
            PreparedStatement preparedStatementInsert = connection.prepareStatement(insertFaTransDetailSql());
            int count = 0;
            int batchSize = 3500;
            for (FaTransDetails dto : dtos) {
                PreparedStatement preparedStatement = preparedStatementInsert;
                Timestamp createdAt = new Timestamp(System.currentTimeMillis());
                Timestamp updatedAt = new Timestamp(createdAt.getTime() + 1);
                preparedStatement.setObject(1, cid);
                preparedStatement.setObject(2, uid);
                preparedStatement.setObject(3, createdAt);
                preparedStatement.setObject(4, updatedAt);
                preparedStatement.setObject(5, Optional.ofNullable(dto.getStatus()).orElse(Constants.ENTITY_ACTIVE));
                preparedStatement.setObject(6, uid);
                preparedStatement.setObject(7, 0);
                preparedStatement.setObject(8, dto.getId());
                preparedStatement.setObject(9, dto.getFaTransHeaderId());
                preparedStatement.setObject(10, dto.getAssetId());
                preparedStatement.setObject(11, dto.getAccountId());
                preparedStatement.setObject(12, dto.getRecordType());
                preparedStatement.setObject(13, dto.getTransactionAmount());
                preparedStatement.setObject(14, dto.getLocalAmount());
                preparedStatement.setObject(15, dto.getDescription());
                preparedStatement.setObject(16, dto.getIsAuto());
                preparedStatement.setObject(17, dto.getIndexItem());
                preparedStatement.addBatch();
                if (count % batchSize == count || (count + 1) == dtos.size()) {
                    preparedStatement.executeBatch();
                    preparedStatement.clearBatch();
                }
                count++;
            }

        });
        return dtos;
    }

    @Override
    public List<ArTransHeader> insertArTransHeader(Long cid, String uid, List<ArTransHeader> dtos) {
        Session session = currentSession();
        session.doWork(connection -> {
            PreparedStatement preparedStatementInsert = connection.prepareStatement(insertArTransHeaderSql());
            int count = 0;
            int batchSize = 3500;
            for (ArTransHeader dto : dtos) {
                PreparedStatement preparedStatement = preparedStatementInsert;
                Timestamp createdAt = new Timestamp(System.currentTimeMillis());
                Timestamp updatedAt = new Timestamp(createdAt.getTime() + 1);
                preparedStatement.setObject(1, cid);
                preparedStatement.setObject(2, uid);
                preparedStatement.setObject(3, createdAt);
                preparedStatement.setObject(4, updatedAt);
                preparedStatement.setObject(5, Optional.ofNullable(dto.getStatus()).orElse(Constants.ENTITY_ACTIVE));
                preparedStatement.setObject(6, uid);
                preparedStatement.setObject(7, 0);
                preparedStatement.setObject(8, dto.getId());
                preparedStatement.setObject(9, dto.getTransactionTypeId());
                preparedStatement.setObject(10, 0L);
                preparedStatement.setObject(11, dto.getFromCurrencyId());
                preparedStatement.setObject(12, dto.getExchangeRateId());
                preparedStatement.setObject(13, dto.getExchangeRate());
                preparedStatement.setObject(14, dto.getDescription());
                preparedStatement.setObject(15, dto.getDocumentNumber());
                preparedStatement.setObject(16, dto.getReferenceDocument());
                preparedStatement.setObject(17, toTimestamp(dto.getDocDate()));
                preparedStatement.setObject(18, toTimestamp(dto.getPostingDate()));
                preparedStatement.setObject(19, dto.getSobId());
                preparedStatement.setObject(20, dto.getPeriodId());
                preparedStatement.setObject(21, dto.getSalePersonId());
                preparedStatement.setObject(22, dto.getPostingType());
                preparedStatement.setObject(23, dto.getApprovedBy());
                preparedStatement.setObject(24, toTimestamp(dto.getApprovedDate()));
                preparedStatement.setObject(25, dto.getModuleId());
                preparedStatement.setObject(26, dto.getFiscalYearId());
                preparedStatement.setObject(27, dto.getPaymentMethod());
                preparedStatement.setObject(28, "");
                preparedStatement.setObject(29, dto.getPrintFormatId());
                preparedStatement.setObject(30, dto.getTaxId());
                preparedStatement.setObject(31, dto.getTaxCal());
                preparedStatement.setObject(32, dto.getCancelStatus());
                preparedStatement.setObject(33, dto.getArDocType());
                preparedStatement.setObject(34, dto.getType());
                preparedStatement.setObject(35, dto.getTransStage());
                preparedStatement.setObject(36, dto.getCustomerId());
                preparedStatement.setObject(37, toTimestamp(dto.getBaseLineDate()));
                preparedStatement.setObject(38, dto.getTermId());
                preparedStatement.setObject(39, dto.getInternalUnit());
                preparedStatement.setObject(40, dto.getInternalTransaction());
                preparedStatement.setObject(41, toTimestamp(dto.getDueDate()));
                preparedStatement.addBatch();
                if (count % batchSize == count || (count + 1) == dtos.size()) {
                    preparedStatement.executeBatch();
                    preparedStatement.clearBatch();
                }
                count++;
            }
        });
        return dtos;
    }

    @Override
    public List<ArTransDetails> insertArTransDetails(Long cid, String uid, List<ArTransDetails> dtos) {
        Session session = currentSession();
        session.doWork(connection -> {
            PreparedStatement preparedStatementInsert = connection.prepareStatement(insertArTransDetailSql());
            int count = 0;
            int batchSize = 3500;
            for (ArTransDetails dto : dtos) {
                PreparedStatement preparedStatement = preparedStatementInsert;
                Timestamp createdAt = new Timestamp(System.currentTimeMillis());
                Timestamp updatedAt = new Timestamp(createdAt.getTime() + 1);
                preparedStatement.setObject(1, cid);
                preparedStatement.setObject(2, uid);
                preparedStatement.setObject(3, createdAt);
                preparedStatement.setObject(4, updatedAt);
                preparedStatement.setObject(5, Optional.ofNullable(dto.getStatus()).orElse(Constants.ENTITY_ACTIVE));
                preparedStatement.setObject(6, uid);
                preparedStatement.setObject(7, 0);
                preparedStatement.setObject(8, dto.getId());
                preparedStatement.setObject(9, dto.getArTransHeaderId());
                preparedStatement.setObject(10, dto.getAccountId());
                preparedStatement.setObject(11, dto.getRecordType());
                preparedStatement.setObject(12, dto.getBaseAmount());
                preparedStatement.setObject(13, dto.getLocalAmount());
                preparedStatement.setObject(14, dto.getDescription());
                preparedStatement.setObject(15, dto.getReferenceItemId());
                preparedStatement.setObject(16, dto.getTaxId());
                preparedStatement.setObject(17, dto.getIsTax());
                preparedStatement.setObject(18, dto.getInvoiceId());
                preparedStatement.setObject(19, dto.getVendorId());
                preparedStatement.setObject(20, dto.getCustomerId());
                preparedStatement.addBatch();
                if (count % batchSize == count || (count + 1) == dtos.size()) {
                    preparedStatement.executeBatch();
                    preparedStatement.clearBatch();
                }
                count++;
            }
        });
        return dtos;
    }

    @Override
    public List<ApTransHeader> insertApTransHeader(Long cid, String uid, List<ApTransHeader> dtos) {
        Session session = currentSession();
        session.doWork(connection -> {
            PreparedStatement preparedStatementInsert = connection.prepareStatement(insertApTransHeaderSql());
            int count = 0;
            int batchSize = 3500;
            for (ApTransHeader dto : dtos) {
                PreparedStatement preparedStatement = preparedStatementInsert;
                Timestamp createdAt = new Timestamp(System.currentTimeMillis());
                Timestamp updatedAt = new Timestamp(createdAt.getTime() + 1);
                preparedStatement.setObject(1, cid);
                preparedStatement.setObject(2, uid);
                preparedStatement.setObject(3, createdAt);
                preparedStatement.setObject(4, updatedAt);
                preparedStatement.setObject(5, Optional.ofNullable(dto.getStatus()).orElse(Constants.ENTITY_ACTIVE));
                preparedStatement.setObject(6, uid);
                preparedStatement.setObject(7, 0);
                preparedStatement.setObject(8, dto.getId());
                preparedStatement.setObject(9, dto.getTransactionTypeId());
                preparedStatement.setObject(10, 0L);
                preparedStatement.setObject(11, dto.getFromCurrencyId());
                preparedStatement.setObject(12, dto.getExchangeRateId());
                preparedStatement.setObject(13, dto.getExchangeRate());
                preparedStatement.setObject(14, dto.getDescription());
                preparedStatement.setObject(15, dto.getDocumentNumber());
                preparedStatement.setObject(16, dto.getReferenceDocument());
                preparedStatement.setObject(17, toTimestamp(dto.getDocDate()));
                preparedStatement.setObject(18, toTimestamp(dto.getPostingDate()));
                preparedStatement.setObject(19, dto.getSobId());
                preparedStatement.setObject(20, dto.getPeriodId());
                preparedStatement.setObject(21, dto.getSalePersonId());
                preparedStatement.setObject(22, dto.getPostingType());
                preparedStatement.setObject(23, dto.getModuleId());
                preparedStatement.setObject(24, dto.getFiscalYearId());
                preparedStatement.setObject(25, dto.getPaymentMethod());
                preparedStatement.setObject(26, "");
                preparedStatement.setObject(27, dto.getPrintFormatId());
                preparedStatement.setObject(28, dto.getTaxCal());
                preparedStatement.setObject(29, dto.getCancelStatus());
                preparedStatement.setObject(30, dto.getApDocType());
                preparedStatement.setObject(31, dto.getVendorId());
                preparedStatement.setObject(32, dto.getTransStage());
                preparedStatement.setObject(33, dto.getTermId());
                preparedStatement.setObject(34, dto.getInternalUnit());
                preparedStatement.setObject(35, dto.getInternalTransaction());
                preparedStatement.setObject(36, toTimestamp(dto.getBaseLineDate()));
                preparedStatement.setObject(37, toTimestamp(dto.getDueDate()));
                preparedStatement.setObject(38, dto.getType());
                preparedStatement.addBatch();
                if (count % batchSize == count || (count + 1) == dtos.size()) {
                    preparedStatement.executeBatch();
                    preparedStatement.clearBatch();
                }
                count++;
            }
        });
        return dtos;
    }

    @Override
    public List<ApTransDetails> insertApTransDetails(Long cid, String uid, List<ApTransDetails> dtos) {
        Session session = currentSession();
        session.doWork(connection -> {
            PreparedStatement preparedStatementInsert = connection.prepareStatement(insertApTransDetailSql());
            int count = 0;
            int batchSize = 3500;
            for (ApTransDetails dto : dtos) {
                PreparedStatement preparedStatement = preparedStatementInsert;
                Timestamp createdAt = new Timestamp(System.currentTimeMillis());
                Timestamp updatedAt = new Timestamp(createdAt.getTime() + 1);
                preparedStatement.setObject(1, cid);
                preparedStatement.setObject(2, uid);
                preparedStatement.setObject(3, createdAt);
                preparedStatement.setObject(4, updatedAt);
                preparedStatement.setObject(5, Optional.ofNullable(dto.getStatus()).orElse(Constants.ENTITY_ACTIVE));
                preparedStatement.setObject(6, uid);
                preparedStatement.setObject(7, 0);
                preparedStatement.setObject(8, dto.getId());
                preparedStatement.setObject(9, dto.getApTransHeaderId());
                preparedStatement.setObject(10, dto.getAccountId());
                preparedStatement.setObject(11, dto.getRecordType());
                preparedStatement.setObject(12, dto.getBaseAmount());
                preparedStatement.setObject(13, dto.getLocalAmount());
                preparedStatement.setObject(14, dto.getDescription());
                preparedStatement.setObject(15, dto.getReferenceItemId());
                preparedStatement.setObject(16, dto.getTaxId());
                preparedStatement.setObject(17, dto.getIsTax());
                preparedStatement.setObject(18, dto.getInvoiceId());
                preparedStatement.setObject(19, dto.getVendorId());
                preparedStatement.addBatch();
                if (count % batchSize == count || (count + 1) == dtos.size()) {
                    preparedStatement.executeBatch();
                    preparedStatement.clearBatch();
                }
                count++;
            }
        });
        return dtos;
    }

    @Override
    public List<PrePayment> insertOrUpdatePrePayment(Long cid, String uid, List<PrePayment> dtos) {
        Session session = currentSession();
        session.doWork(connection -> {
            PreparedStatement preparedStatementInsert = connection.prepareStatement(insertPrePaymentSql());
            int count = 0;
            int batchSize = 3500;
            for (PrePayment dto : dtos) {
                PreparedStatement preparedStatement = preparedStatementInsert;
                Timestamp createdAt = new Timestamp(System.currentTimeMillis());
                Timestamp updatedAt = new Timestamp(createdAt.getTime() + 1);
                preparedStatement.setObject(1, cid);
                preparedStatement.setObject(2, uid);
                preparedStatement.setObject(3, createdAt);
                preparedStatement.setObject(4, updatedAt);
                preparedStatement.setObject(5, Optional.ofNullable(dto.getStatus()).orElse(Constants.ENTITY_ACTIVE));
                preparedStatement.setObject(6, uid);
                preparedStatement.setObject(7, 0);
                preparedStatement.setObject(8, dto.getId());
                preparedStatement.setObject(9, dto.getPrepaymentCode());
                preparedStatement.setObject(10, dto.getPrepaymentName());
                preparedStatement.setObject(11, dto.getPrepaymentType());
                preparedStatement.setObject(12, dto.getTransactionTypeId());
                preparedStatement.setObject(13, dto.getDocumentTypeId());
                preparedStatement.setObject(14, toTimestamp(dto.getStartDate()));
                preparedStatement.setObject(15, toTimestamp(dto.getEndDate()));
                preparedStatement.setObject(16, dto.getCurrencyId());
                preparedStatement.setObject(17, dto.getPrepaymentSum());
                preparedStatement.setObject(18, dto.getDescription());
                preparedStatement.setObject(19, dto.getPrepaymentMethod());
                preparedStatement.setObject(20, dto.getPrepaymentAcct());
                preparedStatement.setObject(21, dto.getReferenceId());
                preparedStatement.setObject(22, dto.getRecordType());
                preparedStatement.setObject(23, dto.getControllingAreaId());
                preparedStatement.setObject(24, dto.getActivityCenterObjectId());
                preparedStatement.setObject(25, dto.getCoaId());
                preparedStatement.setObject(26, dto.getSobId());
                preparedStatement.setObject(27, dto.getAllowStatus());
                preparedStatement.setObject(28, dto.getNumPeriodAllo());
                preparedStatement.setObject(29, dto.getActionAllo());
                preparedStatement.addBatch();
                if (count % batchSize == count || (count + 1) == dtos.size()) {
                    preparedStatement.executeBatch();
                    preparedStatement.clearBatch();
                }
                count++;
            }
        });
        return dtos;
    }

    @Override
    public List<PrePaymentSetting> insertOrUpdatePrePaymentSetting(Long cid, String uid, List<PrePaymentSetting> dtos) {
        Session session = currentSession();
        session.doWork(connection -> {
            PreparedStatement preparedStatementInsert = connection.prepareStatement(insertPrePaymentSettingSql());
            int count = 0;
            int batchSize = 3500;
            for (PrePaymentSetting dto : dtos) {
                PreparedStatement preparedStatement = preparedStatementInsert;
                Timestamp createdAt = new Timestamp(System.currentTimeMillis());
                Timestamp updatedAt = new Timestamp(createdAt.getTime() + 1);
                preparedStatement.setObject(1, cid);
                preparedStatement.setObject(2, uid);
                preparedStatement.setObject(3, createdAt);
                preparedStatement.setObject(4, updatedAt);
                preparedStatement.setObject(5, Optional.ofNullable(dto.getStatus()).orElse(Constants.ENTITY_ACTIVE));
                preparedStatement.setObject(6, uid);
                preparedStatement.setObject(7, 0);
                preparedStatement.setObject(8, dto.getId());
                preparedStatement.setObject(9, dto.getPrepaymentId());
                preparedStatement.setObject(10, dto.getRateReceived());
                preparedStatement.setObject(11, dto.getAmtReceived());
                preparedStatement.setObject(12, dto.getAcctReceived());
                preparedStatement.setObject(13, dto.getDaysAllotted());
                preparedStatement.addBatch();
                if (count % batchSize == count || (count + 1) == dtos.size()) {
                    preparedStatement.executeBatch();
                    preparedStatement.clearBatch();
                }
                count++;
            }
        });
        return dtos;
    }

    @Override
    public List<PrePaymentAllo> insertOrUpdatePrePaymentAllo(Long cid, String uid, List<PrePaymentAllo> dtos) {
        Session session = currentSession();
        session.doWork(connection -> {
            PreparedStatement preparedStatementInsert = connection.prepareStatement(insertPrePaymentAlloSql());
            int count = 0;
            int batchSize = 3500;
            for (PrePaymentAllo dto : dtos) {
                PreparedStatement preparedStatement = preparedStatementInsert;
                Timestamp createdAt = new Timestamp(System.currentTimeMillis());
                Timestamp updatedAt = new Timestamp(createdAt.getTime() + 1);
                preparedStatement.setObject(1, cid);
                preparedStatement.setObject(2, uid);
                preparedStatement.setObject(3, createdAt);
                preparedStatement.setObject(4, updatedAt);
                preparedStatement.setObject(5, Optional.ofNullable(dto.getStatus()).orElse(Constants.ENTITY_ACTIVE));
                preparedStatement.setObject(6, uid);
                preparedStatement.setObject(7, 0);
                preparedStatement.setObject(8, dto.getId());
                preparedStatement.setObject(9, dto.getPrepaymentSettingId());
                preparedStatement.setObject(10, dto.getActivityCenterObjectId());
                preparedStatement.setObject(11, dto.getControllingAreaId());
                preparedStatement.addBatch();
                if (count % batchSize == count || (count + 1) == dtos.size()) {
                    preparedStatement.executeBatch();
                    preparedStatement.clearBatch();
                }
                count++;
            }
        });
        return dtos;
    }

}
