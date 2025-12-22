package com.xdp.erp.accounting.repo.custom;

import com.xdp.erp.accounting.model.GlTransDetails;
import com.xdp.erp.accounting.model.GlTransHeader;
import com.xdp.fm.sdk.utils.Constants;
import com.xdp.fm.sdk.utils.StringUtils;
import jakarta.persistence.EntityManager;
import org.hibernate.Session;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

@Repository
public class GlTransHeaderHistoryCustom implements RunningImportRepo {
    @Value("${dbschema:scm_inv_service}")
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
                .append("tax_id, tax_cal, name_partner, address, cancel_status, cancel_from_id \n")
                .append(") VALUES ( \n")
                .append(StringUtils.generateSymbolByQuantity(39, "?"))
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

    @Override
    public List<GlTransHeader> insertOrUpdateGlTrans(Long cid, String uid, List<GlTransHeader> dtos) {
        Session session = currentSession();
        session.doWork(connection -> {
            PreparedStatement preparedStatementInsert = connection.prepareStatement(insertGlTransHeaderSql());
            PreparedStatement preparedStatementUpdate = connection.prepareStatement(updateGlTransHeaderSql());
            int count = 0;
            int batchSize = 3500;
            for (GlTransHeader dto : dtos) {
                PreparedStatement preparedStatement = dto.getId() != null ? preparedStatementUpdate : preparedStatementInsert;
                if (dto.getId() == null) {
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
                    preparedStatement.setObject(17, dto.getDocDate());
                    preparedStatement.setObject(18, dto.getPostingDate());
                    preparedStatement.setObject(19, dto.getSobId());
                    preparedStatement.setObject(20, dto.getPeriodId());
                    preparedStatement.setObject(21, dto.getTransactionStage());
                    preparedStatement.setObject(22, dto.getEditFromId());
                    preparedStatement.setObject(23, dto.getSalePersonId());
                    preparedStatement.setObject(24, dto.getPostingType());
                    preparedStatement.setObject(25, dto.getFuncType());
                    preparedStatement.setObject(26, dto.getFuncId());
                    preparedStatement.setObject(27, dto.getApprovedBy());
                    preparedStatement.setObject(28, dto.getApprovedDate());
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
                } else {
                    preparedStatement.setObject(1, uid);
                    preparedStatement.setObject(2, new Timestamp(System.currentTimeMillis()));
                    preparedStatement.setObject(3, Optional.ofNullable(dto.getVersion()).orElse(0L) + 1);
                    preparedStatement.setObject(4, dto.getStatus());
                    preparedStatement.setObject(5, dto.getTransactionTypeId());
                    preparedStatement.setObject(6, dto.getDocumentTypeId());
                    preparedStatement.setObject(7, dto.getCurrencyId());
                    preparedStatement.setObject(8, dto.getExchangeRateId());
                    preparedStatement.setObject(9, dto.getExchangeRate());
                    preparedStatement.setObject(10, dto.getDescription());
                    preparedStatement.setObject(11, dto.getDocumentNumber());
                    preparedStatement.setObject(12, dto.getReferenceDocument());
                    preparedStatement.setObject(13, dto.getDocDate());
                    preparedStatement.setObject(14, dto.getPostingDate());
                    preparedStatement.setObject(15, dto.getSobId());
                    preparedStatement.setObject(16, dto.getPeriodId());
                    preparedStatement.setObject(17, dto.getTransactionStage());
                    preparedStatement.setObject(18, dto.getEditFromId());
                    preparedStatement.setObject(19, dto.getSalePersonId());
                    preparedStatement.setObject(20, dto.getPostingType());
                    preparedStatement.setObject(21, dto.getFuncType());
                    preparedStatement.setObject(22, dto.getFuncId());
                    preparedStatement.setObject(23, dto.getApprovedBy());
                    preparedStatement.setObject(24, dto.getApprovedDate());
                    preparedStatement.setObject(25, dto.getModuleId());
                    preparedStatement.setObject(26, dto.getFiscalYearId());
                    preparedStatement.setObject(27, dto.getPaymentMethod());
                    preparedStatement.setObject(28, dto.getPrintFormatNumber());
                    preparedStatement.setObject(29, dto.getPrintFormatId());
                    preparedStatement.setObject(30, dto.getTaxId());
                    preparedStatement.setObject(31, dto.getTaxCal());
                    preparedStatement.setObject(32, dto.getNamePartner());
                    preparedStatement.setObject(33, dto.getAddress());
                    preparedStatement.setObject(34, dto.getCancelStatus());
                    preparedStatement.setObject(35, dto.getCancelFromId());
                    preparedStatement.setObject(36, cid);
                    preparedStatement.setObject(37, dto.getId());
                }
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
                PreparedStatement preparedStatement = dto.getId() != null ? preparedStatementUpdate : preparedStatementInsert;
                if (dto.getId() == null) {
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
                } else {
                    preparedStatement.setObject(1, uid);
                    preparedStatement.setObject(2, new Timestamp(System.currentTimeMillis()));
                    preparedStatement.setObject(3, Optional.ofNullable(dto.getVersion()).orElse(0L) + 1);
                    preparedStatement.setObject(4, dto.getStatus());
                    preparedStatement.setObject(5, dto.getGlTransHeaderId());
                    preparedStatement.setObject(6, dto.getAccountId());
                    preparedStatement.setObject(7, dto.getRecordType());
                    preparedStatement.setObject(8, dto.getTransactionAmount());
                    preparedStatement.setObject(9, dto.getLocalAmount());
                    preparedStatement.setObject(10, dto.getDescription());
                    preparedStatement.setObject(11, dto.getReferenceItemId());
                    preparedStatement.setObject(12, dto.getTaxId());
                    preparedStatement.setObject(13, dto.getOldId());
                    preparedStatement.setObject(14, dto.getIsTax());
                    preparedStatement.setObject(15, cid);
                    preparedStatement.setObject(16, dto.getId());
                }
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
