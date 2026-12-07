package com.xdp.erp.accounting.utils;

import com.xdp.lib.utils.BusinessState;
import lombok.Getter;

public class Constants extends com.xdp.lib.utils.Constants {

    @Getter
    public enum ValidationCode implements BusinessState {
        // Common (0001 - 0099)
        data_not_found("0001", "common.data.not_found", "common.data.not_found"),

        // AssetAccountingService (1001 - 1099)
        asset_id_is_required("1001", "asset.id_is_required", "asset-id-is-required"),
        asset_accounting_already_existed("1002", "asset.accounting_already_existed", "asset-accounting-already-existed"),

        // AssetTransferService (1100 - 1199)
        asset_transfer_not_found("1101", "asset.transfer_not_found", "asset-transfer-not-found"),

        // Common / Shared (used across many services) (13)
        invalid_workflow("2001", "invalid_workflow", "invalid-workflow"),
        not_input("2002", "not_input", "not-input"),
        error_convert_json("2003", "error_convert_json", "error-convert-json"),
        common_export_not_found_file("2004", "common_export_not_found_file", "common.export.not_found.file"),
        period_id_is_null("2005", "period_id_is_null", "period_id_is_null"),
        type_not_found("2006", "type_not_found", "type-not-found"),
        company_code_is_inactive("2007", "company_code_is_inactive", "company-code-is-inactive"),
        posting_date_is_null("2008", "posting_date_is_null", "posting_date_is_null"),
        sob_id_is_null("2009", "sob_id_is_null", "sob_id_is_null"),
        period_is_not_open("2010", "period_is_not_open", "period_is_not_open"),
        transaction_header_not_found("2011", "transaction_header_not_found", "transaction-header-not-found"),
        not_found_period_in_fiscal_year("2012", "not_found_period_in_fiscal_year", "Not-found-period-in-fiscal-year"),
        common_export_not_found_data("2013", "common_export_not_found_data", "common.export.not_found.data"),

        // APTransHeaderService (1)
        report_not_found("2014", "report_not_found", "report-not-found"),

        // AccountCustomerHistoryService (2)
        invalid_period_id("2015", "invalid_period_id", "invalid-period-id"),
        invalid_account_id("2016", "invalid_account_id", "invalid-account-id"),

        // ApTransHeaderService (46)
        items_can_not_be_empty("2017", "items_can_not_be_empty", "items-can-not-be-empty"),
        debit_and_credit_not_equal("2018", "debit_and_credit_not_equal", "debit_and_credit_not_equal"),
        no_account_for_sob_and_transaction_type("2019", "no_account_for_sob_and_transaction_type", "no-account-for-sob-and-transaction-type"),
        missing_data_payment("2020", "missing_data_payment", "missing-data-payment"),
        process_type_not_found("2021", "process_type_not_found", "process-type-not-found"),
        process_type_not_configured("2022", "process_type_not_configured", "process-type-not-configured"),
        a_transaction_must_include_at_least_one_supplier_account_object("2023", "a_transaction_must_include_at_least_one_supplier_account_object", "a-transaction-must-include-at-least-one-supplier-account-object"),
        transaction_type_id_is_null("2024", "transaction_type_id_is_null", "transaction_type_id_is_null"),
        currency_is_null("2025", "currency_is_null", "currency_is_null"),
        doc_date_is_null("2026", "doc_date_is_null", "doc_date_is_null"),
        exchange_rate_is_null("2027", "exchange_rate_is_null", "exchange_rate_is_null"),
        module_id_is_null("2028", "module_id_is_null", "module_id_is_null"),
        vendor_id_is_null("2029", "vendor_id_is_null", "vendor_id_is_null"),
        doc_type_is_null("2030", "doc_type_is_null", "doc_type_is_null"),
        cancel_status_is_null("2031", "cancel_status_is_null", "cancel_status_is_null"),
        posting_type_is_null("2032", "posting_type_is_null", "posting_type_is_null"),
        transcoa_not_found_with_sobid_and_transtypeid("2033", "transcoa_not_found_with_sobid_and_transtypeid", "TransCoa-not-found-with-sobId-and-transTypeId"),
        account_id_is_null("2034", "account_id_is_null", "account_id_is_null"),
        currency_account_not_equals_currency_transaction("2035", "currency_account_not_equals_currency_transaction", "currency-account-not-equals-currency-transaction"),
        tech_clearing_not_found("2036", "tech_clearing_not_found", "tech-clearing-not-found"),
        retirement_disposal_another_transaction_asset("2037", "retirement_disposal_another_transaction_asset", "retirement_disposal_another_transaction_asset"),
        document_type_id_is_null("2038", "document_type_id_is_null", "document_type_id_is_null"),
        auto_field_not_found("2039", "auto_field_not_found", "auto-field-not-found"),
        debit_or_credit_is_zero("2040", "debit_or_credit_is_zero", "debit_or_credit_is_zero"),
        cancelled_record_not_found("2041", "cancelled_record_not_found", "cancelled-record-not-found"),
        trans_header_start_depr_date_is_not_match("2042", "trans_header_start_depr_date_is_not_match", "trans-header-start-depr-date-is-not-match"),
        period_is_invalid("2043", "period_is_invalid", "period-is-invalid"),
        please_open_period("2044", "please_open_period", "please-open-period"),
        ap_trans_header_not_found("2045", "ap_trans_header_not_found", "ap-trans-header-not-found"),
        fm_data_processing_error("2046", "fm_data_processing_error", "fm-data-processing-error"),
        no_data_in_period("2047", "no_data_in_period", "no_data_in_period"),
        invalid_isemployee("2048", "invalid_isemployee", "invalid-isEmployee"),
        invalid_vendor_group_id("2049", "invalid_vendor_group_id", "invalid-vendor-group-id"),
        invalid_docdate("2050", "invalid_docdate", "invalid-docDate"),
        invalid_posting_date("2051", "invalid_posting_date", "invalid-posting-date"),
        invalid_payment_method("2052", "invalid_payment_method", "invalid-payment-method"),
        invalid_base_amount("2053", "invalid_base_amount", "invalid-base-amount"),
        invalid_document_type_id("2054", "invalid_document_type_id", "invalid-document-type-id"),
        invalid_transaction_type_id("2055", "invalid_transaction_type_id", "invalid-transaction-type-id"),
        invalid_currency("2056", "invalid_currency", "invalid-currency"),
        invalid_module_id("2057", "invalid_module_id", "invalid-module-id"),
        invalid_functype("2058", "invalid_functype", "invalid-funcType"),
        invalid_vendor("2059", "invalid_vendor", "invalid-vendor"),
        invalid_vendor_code("2060", "invalid_vendor_code", "invalid-vendor-code"),
        invalid_vendor_name("2061", "invalid_vendor_name", "invalid-vendor-name"),
        data_invalid("2062", "data_invalid", "data-invalid"),

        // ArTransHeaderService (5)
        ar_trans_headers_not_found("2063", "ar_trans_headers_not_found", "ar-trans-headers-not-found"),
        customer_id_is_null("2064", "customer_id_is_null", "customer_id_is_null"),
        id_not_found("2065", "id_not_found", "id-not-found"),
        credit_limit_exceeded("2066", "credit_limit_exceeded", "credit-limit-exceeded"),
        edit_from_id_is_null("2067", "edit_from_id_is_null", "edit_from_id_is_null"),

        // BalanceSheetReportService (1)
        not_found_from_account_code_in_criteria("2068", "not_found_from_account_code_in_criteria", "Not-found-from-account-code-in-criteria"),

        // CarryForwardService (5)
        carry_forward_exist("2069", "carry_forward_exist", "carry-forward-exist"),
        transaction_type_not_found_in_sob("2070", "transaction_type_not_found_in_sob", "transaction-type-not-found-in-sob"),
        account_receiver_not_found("2071", "account_receiver_not_found", "account-receiver-not-found"),
        account_sender_not_found("2072", "account_sender_not_found", "account-sender-not-found"),
        carryforward_item_not_found("2073", "carryforward_item_not_found", "carryforward-item-not-found"),

        // CoProfitPlanService (5)
        invalid_code("2074", "invalid_code", "invalid-code"),
        coprofitplan_code_existed("2075", "coprofitplan_code_existed", "coProfitPlan-code-existed"),
        coprofitplan_object_existed("2076", "coprofitplan_object_existed", "coProfitPlan-object-existed"),
        coprofitplan_code_not_existed("2077", "coprofitplan_code_not_existed", "coProfitPlan-code-not-existed"),
        coprofitplan_not_existed("2078", "coprofitplan_not_existed", "coProfitPlan-not-existed"),

        // EInvoiceService (2)
        e_invoice_has_been_already_existed_with_ref_id("2079", "e_invoice_has_been_already_existed_with_ref_id", "e-invoice-has-been-already-existed-with-ref-id"),
        e_invoice_not_found("2080", "e_invoice_not_found", "e-invoice-not-found"),

        // EREAccountingDeclarationService (3)
        duplicate_data_with_this_code("2081", "duplicate_data_with_this_code", "duplicate-data-with-this-code"),
        ere_account_is_existed("2082", "ere_account_is_existed", "ere-account-is-existed"),
        ere_accounting_declaration_is_using("2083", "ere_accounting_declaration_is_using", "ere-accounting-declaration-is-using"),

        // ExRateEvaluateService (5)
        ere_existed("2084", "ere_existed", "ERE_existed"),
        ere_account_not_found("2085", "ere_account_not_found", "ERE_account-not-found"),
        no_transactions_found("2086", "no_transactions_found", "no-transactions-found"),
        re_evaluate_account_found("2087", "re_evaluate_account_found", "re-evaluate-account-found"),
        future_period_not_found("2088", "future_period_not_found", "future-period-not-found"),

        // ExcelCommon (1)
        sheet_name_is_wrong("2089", "sheet_name_is_wrong", "sheet-name-is-wrong"),

        // FaTransHeaderService (9)
        asset_id_cannot_be_empty("2090", "asset_id_cannot_be_empty", "asset-id-cannot-be-empty"),
        period_id_cannot_be_empty_fa("2091", "period_id_cannot_be_empty_fa", "period-id-cannot-be-empty-fa"),
        allocation_cannot_be_empty("2092", "allocation_cannot_be_empty", "allocation-cannot-be-empty"),
        fiscal_year_is_null("2093", "fiscal_year_is_null", "fiscal_year_is_null"),
        asset_group_id_is_null("2094", "asset_group_id_is_null", "asset_group_id_is_null"),
        not_found_period("2095", "not_found_period", "Not-found-period"),
        no_data_to_update("2096", "no_data_to_update", "no-data-to-update"),
        import_data_empty("2097", "import_data_empty", "import_data_empty"),
        create_batch_failed("2098", "create_batch_failed", "create-batch-failed"),

        // FinancialStatementReportService (1)
        first_period_of_fiscal_year_not_found("2099", "first_period_of_fiscal_year_not_found", "first-period-of-fiscal-year-not-found"),

        // GlTransHeaderService (6)
        account_or_activity_center_required("2100", "account_or_activity_center_required", "account-or-activity-center-required"),
        cant_edit_from_this_transaction("2101", "cant_edit_from_this_transaction", "cant-edit-from-this-transaction"),
        func_id_can_not_null("2102", "func_id_can_not_null", "func_id_can_not_null"),
        from_date_is_empty("2103", "from_date_is_empty", "from-date-is-empty"),
        to_date_is_empty("2104", "to_date_is_empty", "to-date-is-empty"),
        gl_id_not_found("2105", "gl_id_not_found", "gl-id-not-found"),

        // ImportTransactionAPService (3)
        file_can_not_be_empty("2106", "file_can_not_be_empty", "file-can-not-be-empty"),
        sheet_not_found("2107", "sheet_not_found", "sheet-not-found"),
        sheet_has_no_data("2108", "sheet_has_no_data", "sheet-has-no-data"),

        // OffsettingAccountService (5)
        offsetting_not_found("2109", "offsetting_not_found", "offsetting_not_found"),
        invalid_offsetting_account("2110", "invalid_offsetting_account", "invalid-offsetting-account"),
        invalid_posting_type("2111", "invalid_posting_type", "invalid-posting-type"),
        reference_item_id_not_found("2112", "reference_item_id_not_found", "reference_item_id_not_found"),
        offset_for_multiple_debit_and_credit_is_not_implemented_yet("2113", "offset_for_multiple_debit_and_credit_is_not_implemented_yet", "offset_for_multiple_debit_and_credit_is_not_implemented_yet"),

        // PosAccountingService (2)
        customer_code_is_required("2114", "customer_code_is_required", "customer-code-is-required"),
        payment_list_is_required("2115", "payment_list_is_required", "payment-list-is-required"),

        // PrePaymentService (10)
        num_period_allo_invalid("2116", "num_period_allo_invalid", "num_period_allo_invalid"),
        unexpected_error("2117", "unexpected_error", "unexpected-error"),
        prepayment_not_found("2118", "prepayment_not_found", "prepayment-not-found"),
        co_element_detail_not_found("2119", "co_element_detail_not_found", "co-element-detail-not-found"),
        prepayment_setting_not_found("2120", "prepayment_setting_not_found", "prepayment-setting-not-found"),
        prepayment_allocation_not_found("2121", "prepayment_allocation_not_found", "prepayment-allocation-not-found"),
        from_date_period_id_not_found("2122", "from_date_period_id_not_found", "from-date-period-id-not-found"),
        to_date_period_id_not_found("2123", "to_date_period_id_not_found", "to-date-period-id-not-found"),
        from_date_is_null("2124", "from_date_is_null", "from-date-is-null"),
        to_date_is_null("2125", "to_date_is_null", "to-date-is-null"),

        // ReportCashFlowService (1)
        from_account_code_required_non_null("2126", "from_account_code_required_non_null", "from-account-code-required-non-null"),

        // ReportDetailAccountServiceV2 (4)
        common_input_validate_not_blank_request("2127", "common_input_validate_not_blank_request", "common.input.validate.not_blank.request"),
        common_input_validate_not_blank_account_id("2128", "common_input_validate_not_blank_account_id", "common.input.validate.not_blank.account_id"),
        common_input_validate_not_blank_from_to_date("2129", "common_input_validate_not_blank_from_to_date", "common.input.validate.not_blank.from_to_date"),
        period_not_found("2130", "period_not_found", "period-not-found"),

        // SaveViewFilterService (1)
        save_view_not_found("2131", "save_view_not_found", "save-view-not-found"),

        // StatementIncomeReportService (1)
        not_found_from_account_code("2132", "not_found_from_account_code", "Not-found-from-account-code"),

        // SupportService (1)
        not_found_config_generate_code("2133", "not_found_config_generate_code", "not_found_config_generate_code"),

        // TaxObligationReportService (2)
        period_not_found_for_from_date("2134", "period_not_found_for_from_date", "period-not-found-for-from-date"),
        period_not_found_for_to_date("2135", "period_not_found_for_to_date", "period-not-found-for-to-date"),

        // TaxReportConfigService (1)
        item_name_is_required("2136", "item_name_is_required", "item-name-is-required"),

        // TreasuryCalculator (8)
        interest_type_required("2137", "interest_type_required", "interest-type-required"),
        interest_rate_required("2138", "interest_rate_required", "interest-rate-required"),
        floating_interest_rate_config_required("2139", "floating_interest_rate_config_required", "floating-interest-rate-config-required"),
        unsupported_interest_type("2140", "unsupported_interest_type", "unsupported-interest-type"),
        interest_calculation_method_required("2141", "interest_calculation_method_required", "interest-calculation-method-required"),
        unsupported_interest_calculation_method("2142", "unsupported_interest_calculation_method", "unsupported-interest-calculation-method"),
        invalid_compound_frequency("2143", "invalid_compound_frequency", "invalid-compound-frequency"),
        cannot_build_interest_calculation_detail("2144", "cannot_build_interest_calculation_detail", "cannot-build-interest-calculation-detail"),

        // TreasuryForecastService (14)
        treasury_forecast_empty("2145", "treasury_forecast_empty", "treasury-forecast-empty"),
        forecast_not_found("2146", "forecast_not_found", "forecast-not-found"),
        treasury_profile_forecast_already_exists("2147", "treasury_profile_forecast_already_exists", "treasury-profile-forecast-already-exists"),
        interest_config_not_found("2148", "interest_config_not_found", "interest-config-not-found"),
        unsupported_repayment_cycle("2149", "unsupported_repayment_cycle", "unsupported-repayment-cycle"),
        term_or_repayment_cycle_is_null("2150", "term_or_repayment_cycle_is_null", "term-or-repayment-cycle-is-null"),
        unsupported_term_unit("2151", "unsupported_term_unit", "unsupported-term-unit"),
        invalid_repayment_cycle("2152", "invalid_repayment_cycle", "invalid-repayment-cycle"),
        installments_must_be_greater_than_zero("2153", "installments_must_be_greater_than_zero", "installments-must-be-greater-than-zero"),
        invalid_treasury_type_of_profile("2154", "invalid_treasury_type_of_profile", "invalid-treasury-type-of-profile"),
        profile_not_found("2155", "profile_not_found", "profile-not-found"),
        transaction_coa_not_found("2156", "transaction_coa_not_found", "transaction-coa-not-found"),
        account_references_not_found("2157", "account_references_not_found", "account-references-not-found"),
        period_default_not_found("2158", "period_default_not_found", "period-default-not-found"),

        // TreasuryHeaderService (8)
        treasury_header_is_required("2159", "treasury_header_is_required", "treasury-header-is-required"),
        treasury_details_is_required("2160", "treasury_details_is_required", "treasury-details-is-required"),
        treasury_transaction_dto_is_required("2161", "treasury_transaction_dto_is_required", "treasury-transaction-dto-is-required"),
        treasury_transaction_dtos_is_required("2162", "treasury_transaction_dtos_is_required", "treasury-transaction-dtos-is-required"),
        treasury_header_not_found("2163", "treasury_header_not_found", "treasury-header-not-found"),
        treasury_details_not_found("2164", "treasury_details_not_found", "treasury-details-not-found"),
        treasury_header_obj_not_found("2165", "treasury_header_obj_not_found", "Treasury Header not found"),
        treasury_details_obj_not_found("2166", "treasury_details_obj_not_found", "Treasury Details not found"),

        // TreasuryJobService (1)
        treasury_profile_not_found("2167", "treasury_profile_not_found", "treasury-profile-not-found"),

        // TreasuryPaymentService (2)
        treasury_payment_is_required("2168", "treasury_payment_is_required", "treasury-payment-is-required"),
        treasury_payment_not_found("2169", "treasury_payment_not_found", "treasury-payment-not-found"),

        // TreasuryProfileService (5)
        cannot_parse_dto("2170", "cannot_parse_dto", "Cannot-parse-DTO"),
        treasury_profile_header_not_found("2171", "treasury_profile_header_not_found", "treasury-profile-header-not-found"),
        treasury_profile_header_is_required("2172", "treasury_profile_header_is_required", "treasury-profile-header-is-required"),
        treasury_profile_header_id_is_required("2173", "treasury_profile_header_id_is_required", "treasury-profile-header-id-is-required"),
        treasury_interests_is_required("2174", "treasury_interests_is_required", "treasury-interests-is-required"),

        // TreasuryTransactionService (9)
        treasury_transaction_is_required("2175", "treasury_transaction_is_required", "treasury-transaction-is-required"),
        treasury_profile_obj_not_found("2176", "treasury_profile_obj_not_found", "Treasury Profile not found"),
        period_from_must_be_before_period_to("2177", "period_from_must_be_before_period_to", "period-from-must-be-before-period-to"),
        invalid_treasury_transaction_type("2178", "invalid_treasury_transaction_type", "Invalid treasury transaction type"),
        invalid_state_expected_pending("2179", "invalid_state_expected_pending", "invalid-state-expected-pending"),
        treasury_transaction_not_found("2180", "treasury_transaction_not_found", "treasury-transaction-not-found"),
        treasury_transaction_detail_not_found("2181", "treasury_transaction_detail_not_found", "treasury-transaction-detail-not-found"),
        treasury_transaction_header_not_found("2182", "treasury_transaction_header_not_found", "Treasury transaction Header not found"),
        treasury_transaction_details_not_found("2183", "treasury_transaction_details_not_found", "Treasury transaction Details not found"),

        // --- errorMessage("key")-wrapped static messages (no format args) ---
        // ApTransHeaderService (1)
        asset_id_is_null("2184", "asset_id_is_null", "asset_id_is_null"),

        // ArTransHeaderService (1)
        a_transaction_must_include_at_least_one_customer_account_object("2185", "a_transaction_must_include_at_least_one_customer_account_object", "a-transaction-must-include-at-least-one-customer-account-object"),

        // AssetDeprHeaderService (7)
        cancellation_record_already_exists("2186", "cancellation_record_already_exists", "cancellation-record-already-exists"),
        adjustment_document_includes_retired_asset("2187", "adjustment_document_includes_retired_asset", "adjustment-document-includes-retired-asset"),
        asset_has_depreciation_adjustment_in_period("2188", "asset_has_depreciation_adjustment_in_period", "asset-has-depreciation-adjustment-in-period"),
        asset_already_depreciated_in_later_period("2189", "asset_already_depreciated_in_later_period", "asset-already-depreciated-in-later-period"),
        asset_depr_header_validate_input_current_period_not_found("2190", "asset_depr_header_validate_input_current_period_not_found", "asset_depr_header.validate_input.current_period.not_found"),
        asset_depr_header_validate_input_prev_period_not_found("2191", "asset_depr_header_validate_input_prev_period_not_found", "asset_depr_header.validate_input.prev_period.not_found"),
        asset_depr_header_validate_input_prev_period_not_check("2192", "asset_depr_header_validate_input_prev_period_not_check", "asset_depr_header.validate_input.prev_period.not_check"),

        // AssetTransferService (1)
        asset_not_existed("2193", "asset_not_existed", "asset-not-existed"),

        // FaTransHeaderService (4)
        asset_has_pending_or_draft_record("2194", "asset_has_pending_or_draft_record", "asset-has-pending-or-draft-record"),
        asset_has_adjustment_document("2195", "asset_has_adjustment_document", "asset-has-adjustment-document"),
        depreciated_assets_period("2196", "depreciated_assets_period", "Depreciated_Assets_Period"),
        asset_already_retired("2197", "asset_already_retired", "asset-already-retired"),

        // GlTransHeaderService (10)
        delete_adjustment_records_before_cancel("2198", "delete_adjustment_records_before_cancel", "delete-adjustment-records-before-cancel"),
        currency_id_is_null("2199", "currency_id_is_null", "currency_id_is_null"),
        func_type_id_is_null("2200", "func_type_id_is_null", "func_type_id_is_null"),
        func_id_is_not_null("2201", "func_id_is_not_null", "func_id_is_not_null"),
        recon_account_is_not_posting("2202", "recon_account_is_not_posting", "recon-account-is-not-posting"),
        off_balance_entry_must_have_at_least_one_detail("2203", "off_balance_entry_must_have_at_least_one_detail", "off_balance_entry_must_have_at_least_one_detail"),
        reference_item_id_is_null("2204", "reference_item_id_is_null", "reference_item_id_is_null"),
        local_amount_edit_not_equal_local_amount("2205", "local_amount_edit_not_equal_local_amount", "local-amount-edit-not-equal-local-amount"),
        from_currency_id_not_equal_from_currency_id("2206", "from_currency_id_not_equal_from_currency_id", "from-currency-id-not-equal-from-currency-id"),
        sale_person_user_id_not_existed("2207", "sale_person_user_id_not_existed", "sale-person-user-id-not-existed"),

        // OffsettingAccountService (4)
        offsetting_already_existed("2208", "offsetting_already_existed", "offsetting_already_existed"),
        invalid_offsetting_total_local_amount("2209", "invalid_offsetting_total_local_amount", "invalid_offsetting_total_local_amount"),
        invalid_offsetting_total_transaction_amount("2210", "invalid_offsetting_total_transaction_amount", "invalid_offsetting_total_transaction_amount"),
        invalid_offsetting_account_amount("2211", "invalid_offsetting_account_amount", "invalid_offsetting_account_amount"),

        // PrePaymentService (6)
        prepayment_code_already_exists("2212", "prepayment_code_already_exists", "Prepayment-code-already-exists"),
        prepayment_object_is_required("2213", "prepayment_object_is_required", "Prepayment-object-is-required"),
        total_amount_per_setting_must_be_less_than_sum_prepayment("2214", "total_amount_per_setting_must_be_less_than_sum_prepayment", "Total-amount-per-setting-must-be-less-than-sum-prepayment"),
        before_periods_have_not_allocated_yet("2215", "before_periods_have_not_allocated_yet", "before_periods_have_not_allocated_yet"),
        total_amount_per_setting_must_be_less_than_remaining_prepayment_sum("2216", "total_amount_per_setting_must_be_less_than_remaining_prepayment_sum", "Total-amount-per-setting-must-be-less-than-remaining-prepayment-sum"),
        cannot_delete_because_prepayment_has_been_allocated("2217", "cannot_delete_because_prepayment_has_been_allocated", "Cannot-delete-because-prepayment-has-been-allocated"),

        // TreasuryForecastService (1)
        treasury_profile_not_approved("2218", "treasury_profile_not_approved", "treasury-profile-not-approved"),
        trans_doc_type_is_required("2219", "trans_doc_type_is_required", "trans-doc-type-is-required"),

        // TreasuryHeaderService - báo cáo chi tiết thanh toán vay/tiền gửi (2)
        treasury_payment_detail_report_date_range_is_required("2220", "treasury_payment_detail_report_date_range_is_required", "treasury-payment-detail-report-date-range-is-required"),
        treasury_payment_detail_report_no_cash_account_found("2221", "treasury_payment_detail_report_no_cash_account_found", "treasury-payment-detail-report-no-cash-account-found"),

        // TreasuryTransactionService - báo cáo giao dịch vay/tiền gửi (1)
        treasury_transaction_report_date_range_is_required("2222", "treasury_transaction_report_date_range_is_required", "treasury-transaction-report-date-range-is-required"),
        treasury_transaction_already_paid("2223", "treasury_transaction_already_paid", "treasury-transaction-already-paid"),
        treasury_transaction_state_invalid("2224", "treasury_transaction_state_invalid", "treasury-transaction_state-invalid"),
        treasury_transaction_cancel_status_invalid("2225", "treasury_transaction_cancel_status_invalid", "treasury-transaction-cancel-status-invalid"),
        contract_balance_not_enough("2226", "contract_balance_not_enough", "contract-balance-not-enough"),
        document_number_gl_already_exist("2227", "document_number_gl_already_exist", "document-number-gl-already-exist"),

        // Huỷ hàng loạt chứng từ AP/AR
        cancel_multi_ids_is_empty("2227", "cancel_multi_ids_is_empty", "cancel-multi-ids-is-empty"),
        cancel_posting_type_invalid("2228", "cancel_posting_type_invalid", "cancel-posting-type-invalid"),
        cancel_document_not_approved("2229", "cancel_document_not_approved", "cancel-document-not-approved"),
        cancel_document_invalid_cancel_status("2230", "cancel_document_invalid_cancel_status", "cancel-document-invalid-cancel-status"),
        cancel_document_is_referenced("2231", "cancel_document_is_referenced", "cancel-document-is-referenced"),
        cancel_multi_too_many_ids("2232", "cancel_multi_too_many_ids", "cancel-multi-too-many-ids"),
        cancel_document_from_other_module("2233", "cancel_document_from_other_module", "cancel-document-from-other-module"),

        finish_request_failed("2234", "finish_request_failed", "finish-request-failed"),

        // ContractCreditGuard — giải ngân vượt hạn mức tín dụng của hợp đồng
        contract_credit_disbursement_exceeded("2235", "contract_credit_disbursement_exceeded", "contract-credit-disbursement-exceeded"),
        // ContractCreditGuard — hợp đồng không ở trạng thái Phê duyệt / Hoàn thành ký
        contract_credit_contract_not_selectable("2236", "contract_credit_contract_not_selectable", "contract-credit-contract-not-selectable"),
        treasury_interest_active_is_required("2237", "treasury_interest_active_is_required", "treasury-interest-active-is-required"),
        profile_amount_invalid("2238", "profile_amount_invalid", "profile-amount-invalid"),
        total_disbursement_amount_invalid("2239", "total_disbursement_amount_invalid", "total-disbursement-amount-invalid"),
        treasury_interest_state_invalid("2240", "treasury_interest_state_invalid", "treasury-interest-state-invalid"),
        treasury_interest_type_invalid("2241", "treasury_interest_type_invalid", "treasury-interest-type-invalid"),
        treasury_interest_rate_invalid("2242", "treasury_interest_rate_invalid", "treasury-interest-rate-invalid"),
        treasury_interest_calc_method_invalid("2243", "treasury_interest_calc_method_invalid", "treasury-interest-calc_method-invalid"),
        repayment_cycle_cannot_be_null("2244", "repayment_cycle_cannot_be_null", "repayment-cycle-cannot-be-null"),
        first_repayment_date_cannot_be_null("2245", "first_repayment_date_cannot_be_null", "first-repayment-date-cannot-be-null"),
        repayment_unit_cannot_be_null("2246", "repayment_unit_cannot_be_null", "repayment-unit-cannot-be-null"),
        base_days_cannot_be_null("2247", "base_days_cannot_be_null", "base-days-cannot-be-null"),
        term_unit_cannot_be_null("2248", "term_unit_cannot_be_null", "term-unit-cannot-be-null"),
        maturity_date_cannot_be_null("2249", "maturity_date_cannot_be_null", "maturity-date-cannot-be-null"),
        disbursement_date_cannot_be_null("2250", "maturity_date_cannot_be_null", "maturity-date-cannot-be-null"),
        contract_not_found("2251", "contract_not_found", "contract-not-found"),
        treasury_profile_amount_invalid("2252", "treasury_profile_amount_invalid", "treasury-profile-amount-invalid"),
        total_disbursement_vendor_not_equals("2253", "total_disbursement_vendor_not_equals", "total-disbursement-vendor-not-equals"),
        contract_name_invalid("2254", "contract_name_invalid", "contract-name-invalid"),
        invalid_interest_config("2255", "invalid_interest_config", "invalid-interest-config"),
        one_transaction_only("2256", "one_transaction_only", "one-transaction-only"),
        contract_code_invalid("2257", "contract_code_invalid", "contract-code-invalid"),
        contract_id_invalid("2258", "contract_id_invalid", "contract-id-invalid"),
        effective_date_invalid("2259", "effective_date_invalid", "effective-date-invalid"),
        term_invalid("2260", "term_invalid", "term-invalid"),
        term_unit_invalid("2261", "term_unit", "term-unit"),
        maturity_date_invalid("2262", "maturity_date_invalid", "maturity-date-invalid"),
        use_forecast_invalid("2263", "use_forecast_invalid", "use-forecast-invalid");





        final String code;
        final String title;
        final String msg;

        ValidationCode(String code, String title, String msg) {
            this.code = code;
            this.msg = msg;
            this.title = title;
        }
    }

    public static final String APP_NAME = "erp-accounting-service-v2";

    public static final Integer TRANSACTION_RECORD_TYPE_DEBIT = 1;
    public static final Integer TRANSACTION_RECORD_TYPE_CREDIT = 2;

    public static final Integer ACCOUNT_TYPE_BALANCE_SHEET = 2;
    public static final Integer ACCOUNT_TYPE_REVENUE_COST = 1;
    public static final Integer ACCOUNT_TYPE_EXPENSE_ITEM = 3;
    public static final Integer ACCOUNT_TYPE_CASH = 4; // TK loại tiền (111/112...) - dùng lọc treasury_profile_balance_history

    public static final Integer ACC_FORWARD_TYPE_SENDER = 1;
    public static final Integer ACC_FORWARD_TYPE_RECEIVER = 2;

    public static final Integer AR_PAYMENT_METHOD_CASH = 1; // tien mat

    public static final Integer CONTRA_STATUS_CLOSE = 0; // trạng thái cấn trừ đóng
    public static final Integer CONTRA_STATUS_OPEN = 1; // trạng thái cấn trừ mở
    public static final Integer EOFFICE_REQUEST_STATUS_NEW = 5; // đề nghị thanh toán bên eoffice vừa tạo

    // Trạng thái thanh toán của dòng trong báo cáo tuổi nợ phải thu
    public static final String AGED_PAYMENT_STATUS_UNPAID = "UNPAID"; // còn mở, chưa thanh toán / cấn trừ
    public static final String AGED_PAYMENT_STATUS_PAID_LATE = "PAID_LATE"; // đã thanh toán sau ngày đến hạn

    /** Giá trị lọc trạng thái thanh toán: trống / ALL = tất cả (null); không phân biệt hoa thường. */
    public static String normalizeAgedPaymentStatus(String paymentStatus) {
        if (paymentStatus == null || paymentStatus.isBlank() || "ALL".equalsIgnoreCase(paymentStatus.trim())) {
            return null;
        }
        return paymentStatus.trim().toUpperCase();
    }

    /** Nhãn trạng thái thanh toán dùng khi xuất file. */
    public static String agedPaymentStatusLabel(String paymentStatus) {
        if (AGED_PAYMENT_STATUS_UNPAID.equals(paymentStatus)) {
            return "Chưa thanh toán";
        }
        if (AGED_PAYMENT_STATUS_PAID_LATE.equals(paymentStatus)) {
            return "Đã thanh toán quá hạn";
        }
        return paymentStatus;
    }

    public static final Integer BLOCK_STATUS_CLOSE = 0; // trạng thái block item đóng
    public static final Integer BLOCK_STATUS_OPEN = 1; // trạng thái block item mở

    public static final Integer CANCEL_STATUS_NORMAL = 0; // trạng thái binhg
    public static final Integer CANCEL_STATUS_OPEN = 1; // trạng thái hủy
    public static final Integer CANCEL_STATUS_CANCEL = 2; // trạng thái bị hủy
    public static final Integer CANCEL_STATUS_ADJUSTED = 3; // trạng thái bị hủy
    public static final Boolean TRUE = true;
    public static final Boolean FALSE = false;

    public enum CLASS_NAME {
        FA("FA"),
        GL("GL"),
        AP("AP"),
        AR("AR"),
        TREASURY_PAYMENT("TREASURY_PAYMENT"),
        TREASURY_PROFILE("TREASURY_PROFILE"),
        TREASURY_TRANSACTION("TREASURY_TRANSACTION"),
        TREASURY_HEADER("TREASURY_HEADER");
        String value;
        CLASS_NAME(String v) { this.value = v; }
        public String v(){return value;}
    }

    @Getter
    public enum Entity {
        gl_trans_header("gl_trans_header"),
        ap_trans_header("ap_trans_header"),
        ar_trans_header("ar_trans_header"),
        treasury_header("treasury_header");
        private final String value;

        Entity(String value) {
            this.value = value;
        }

        public static Entity fromValue(String value) {
            for (Entity entity : Entity.values()) {
                if (entity.getValue().equalsIgnoreCase(value)) {
                    return entity;
                }
            }
            throw new IllegalArgumentException("Không tìm thấy Entity cho giá trị: " + value);
        }
    }

    public enum RECON_ACCOUNT_TYPE {
        asset(1)
        , customer(2)
        , vendor(3)
        , account(4)
        , normalAccount(5)
        ;
        Integer value;
        RECON_ACCOUNT_TYPE(Integer v){
            this.value = v;
        }
        public Integer v(){return value;}
    }

    public enum MODULE_ID {
        GL(1L)
        , AR(2L)
        , INV(3L)
        , FA(4L)
        , AP(5L)
        , ALL(6L)
        , PO(7L)
        , POR(-7L)
        , SO(8L)
        , DOR(-8L)
        , TREASURY(14L)
        ;
        Long value;
        MODULE_ID(Long v){
            this.value = v;
        }
        public Long v(){return value;}
    }

    public enum METHOD {
        INPUT(1L)
        , OUTPUT(2L)

        ;
        Long value;
        METHOD(Long v){
            this.value = v;
        }
        public Long v(){return value;}
    }

    public enum FUNC_TYPE {
        gl(0)                             // danh sach giao dich GL
        , carry_forward(1)                 // ket chuyen
        , exchange_rate_evaluate(2)        // danh gia ti gia
        , allocation_of_prepayment(3)      // phan bo tra truoc
        , customer_down_payment(4)         // khach hang tra truoc
        , customer_invoice(5)              // tang giam cong no
        , customer_incoming_payment(6)     // thu tien khach hang
        , vendor_down_payment(7)           // tra truoc nha cung cap
        , vendor_invoice(8)                // tang giam cong no phai thu
        , vendor_outgoing_payment(9)       // thanh toan nha cung cap
        , post_with_clearing(10)           // can tru
        , inventory_import(11)             // nhap kho
        , inventory_export(12)             // xuat kho
        , inventory_transfer(13)           // chuyen kho
        , asset_acquisition(14)            // ghi tang tai san
        , asset_retirement(15)             // ghi giam tai san
        , asset_revaluation(16)            // dieu chinh tai san
        , asset_disposal(17)               // thanh ly tai san
        , asset_group_transfer(18)         // chuyen nhom tai san
        , purchase_order(19)         // PO
        , sale_order(20)         // SO
        , delivery_order(21)         // DO
        , vendor_invoice_po(22)         // // tang giam cong no po
        , customer_invoice_do(23)         // // tang giam cong no do
        , tool_allocation(24)         // // phân bổ ccdc
        , asset_depreciation(25)         // // khấu hao
        , TREASURY_PAYMENT(26) // thanh toan ho so vay
        , TREASURY_TRANSACTION(27) // thanh toan ho so vay
        , off_balance(28)                  // but toan ngoai bang - hach toan 1 ve, khong doi ung
        ;
        Integer value;
        FUNC_TYPE(Integer v){
            this.value = v;
        }
        public Integer v(){return value;}
    }

    public enum EX_RATE_EVALUATE_STAGE {
        draft(1)
        , reviewed(2)
        , approved(3)
        , rejected(4);
        Integer value;
        EX_RATE_EVALUATE_STAGE(Integer v){
            this.value = v;
        }
        public Integer v(){return value;}
    }

    public static enum DEBIT_STATUS {
        beforeDue(1),
        due(2),
        afterDue(3);

        Integer value;

        private DEBIT_STATUS(Integer v) {
            this.value = v;
        }

        public Integer v() {
            return this.value;
        }
    }

    public enum AR_DOC_TYPE {
        customerInvoice(1) // cong no phai thu
        , downPayment(2) // khach hang tra truoc
        , incomingPayment(3) // thu tien khach hang
        , postWithClearing(4) // can tru
        , customerInvoiceDo(5); // cong no phai thu do

        Integer value;
        AR_DOC_TYPE(Integer v){
            this.value = v;
        }
        public Integer v(){return value;}
    }

    public enum AP_DOC_TYPE {

        vendorInvoice(1) // cong no phai tra
        , downPayment(2) // tra truoc nha cung cap
        , outGoingPayment(3) // thanh toan nha cung cap
        , postWithClearing(4) // can tru
        , vendorInvoicePo(5); // cong no phai tra po
        Integer value;
        AP_DOC_TYPE(Integer v){
            this.value = v;
        }
        public Integer v(){return value;}
    }



    public enum TRANSACTION_POSTING_TYPE {
        common(1)
        , invert(2)
        , negative(3)
        , allocation(4);
        Integer value;
        TRANSACTION_POSTING_TYPE(Integer v){
            this.value = v;
        }
        public Integer v(){return value;}
    }

    public enum BATCH_STATUS {
        init(0)
        , approved(1)
        , analyzed(2);
        Integer value;
        BATCH_STATUS(Integer v){
            this.value = v;
        }
        public Integer v(){return value;}
    }

    public enum TRANSACTION_STATUS {
        init(1)
        , posted(2);
        Integer value;
        TRANSACTION_STATUS(Integer v){
            this.value = v;
        }
        public Integer v(){return value;}
    }

    public enum TRANSACTION_HEADER_STATUS {
        draft(1)
        , waiting (2)
        , approved(3)
        , reject(4);
        Integer value;
        TRANSACTION_HEADER_STATUS(Integer v){
            this.value = v;
        }
        public Integer v(){return value;}
    }

    public enum TERM_BASE_DATE {
        invoiceDate(1)
        , orderDate(2)
        , exportDate(3)
        , importDate(4);
        Integer value;
        TERM_BASE_DATE(Integer v){
            this.value = v;
        }
        public Integer v(){return value;}
    }

    public enum TYPE{
        openingBalance(1)  // số dư đầu kỳ
        ,closingBalance(2)  // số dư cuối kỳ
        ,debtIncurred(3) // số phát sinh nợ
        ,creIncurred(4); // số phát sinh có

        Integer value;
        TYPE(Integer v) { this.value = v; }
        public Integer v(){return value;}



    }

    public enum TAX_TYPE {
        input(1)
        , output(2)
        , FCT(3);
        Integer value;
        TAX_TYPE(Integer v){
            this.value = v;
        }
        public Integer v(){return value;}
    }

    public enum TERM_DUE_TYPE {
        byDay(1)
        , byDate(2);
        Integer value;
        TERM_DUE_TYPE(Integer v){
            this.value = v;
        }
        public Integer v(){return value;}
    }

    public enum TERM_DISCOUNT_TYPE {
        byDay(1)
        , byDate(2);
        Integer value;
        TERM_DISCOUNT_TYPE(Integer v){
            this.value = v;
        }
        public Integer v(){return value;}
    }

    public static final Integer STATUS_ACTIVE = 1;

    public static final Integer STATUS_INACTIVE = 0;

    public static final Integer MD_UNIT_TYPE_STANDARD = 1;

    public static final Integer MD_UNIT_TYPE_DEPEND = 0;

    public static final Integer MD_INV_ORG_CENTER = 1;
    public static final Integer MD_INV_ORG_POSITION = 2;
    public static final Integer MD_INV_ORG_INV = 3;

    public enum ORGANIZATION {
        organization(1),
        branch(2),
        division(3)
        ;

        int value;

        ORGANIZATION(int v) {
            this.value = v;
        }

        public int v() {
            return this.value;
        }
    }
    public enum PRICE_TYPE {
        listPrice(1)  // Don gia
        ,discounts(2)  // Chiết khấu cho đơn hàng
        ,surcharges(3) // Phu phi
        ,purchaseCosts(4) // Chi phí mua hàng
        ,tax(5) // Thuế GTGT
        ,otherTax(6) // Thuế khác
        ,otherDiscounts(7);  // Chiết khấu khác
        Integer value;
        PRICE_TYPE(Integer v) { this.value = v; }
        public Integer v(){return value;}
    }
    public enum PURPOSE {
        po(1)  // Ap dung cho don hang
        ,item(2);  // Ap dung cho hhvt

        Integer value;
        PURPOSE(Integer v) { this.value = v; }
        public Integer v(){return value;}
    }

    public enum ASSET_STATUS {
        not_use(1)  // chua su dung
        ,in_use(2)  // dang su dung
        ,retired(3);
        Integer value;
        ASSET_STATUS(Integer v) { this.value = v; }
        public Integer v(){return value;}
    }

    public enum FLOW {
        purchase_input_warehouse(1)  // Mua hàng nhập kho
        ,purchase_assets(2)  // mua tài sản qua PO
        ,output_warehouse_assets(3);// xuất kho tài sản

        Integer value;
        FLOW(Integer v) { this.value = v; }
        public Integer v(){return value;}
    }

    public enum FLOW_PO {
        purchase_input_warehouse(1)  // Mua hàng nhập kho
        ,cost_site(2)  // Dịch vụ chi phí
        ,cost_statistical_figures(3)  // Chỉ số thống kê
        ,cost_work_order(4)  // "Lệnh sản xuất
        ,assets(5);// tài sản

        Integer value;
        FLOW_PO(Integer v) { this.value = v; }
        public Integer v(){return value;}
    }
    public enum PURCHASE_ORDER_STAGE {
        draft(1), // "Nháp",
        waitingForApproval(2), // "Chờ phê duyệt",
        approval(3), // "Phê duyệt",
        inProgress(4), // "Đang thực hiện",
        rejected(5), // "Từ chối",
        cancel(6), // "Hủy bỏ",
        completed(7); // "Hoàn thành",

        Integer value;
        PURCHASE_ORDER_STAGE(Integer v) { this.value = v; }
        public Integer v(){return value;}
    }

    public enum PURCHASE_REQUEST_STAGE {
        draft(1),// "Nháp",
        waitingApproval(2),// "Chờ phê duyệt",
        approval(3),// "Phê duyệt",
        cancel(4);// "Hủy bỏ",

        Integer value;
        PURCHASE_REQUEST_STAGE(Integer v) { this.value = v; }
        public Integer v(){return value;}
    }
    public enum PRICE_SETTING {
        quantity(1),// "số lượng",
        percentage(2);// "phần trăm",

        Integer value;
        PRICE_SETTING(Integer v) { this.value = v; }
        public Integer v(){return value;}
    }
    public enum POSITIVE {
        positive(true),// "duong",
        negative(false);// "am",

        Boolean value;
        POSITIVE(Boolean v) { this.value = v; }
        public Boolean v(){return value;}
    }

    public enum ACCOUNT_MAPPING_TYPE {
        groupCostElement(1);// "Nhóm tài khoản",

        Integer value;
        ACCOUNT_MAPPING_TYPE(Integer v) { this.value = v; }
        public Integer v(){return value;}
    }

    public enum STATE {
        draft("DRAFT"),// "nháp",
        pending("PENDING"), // "chờ phê duyệt"
        cancel("CANCELED"), //huỷ
        approve("APPROVED"), //phê duyệt
        rejected("REJECTED"); //từ chối
        String value;
        STATE(String v) { this.value = v; }
        public String v(){return value;}
    }

    public enum AUTO_FIELD_METHOD {
        method_import(1),// "nhập",
        method_export(2); // "xuất"
        Integer value;
        AUTO_FIELD_METHOD(Integer v) { this.value = v; }
        public Integer v(){return value;}
    }

    public enum ASSET_TYPE {
        asset(1),// "tài sản",
        tool(2); // "công cụ dụng cụ"
        Integer value;
        ASSET_TYPE(Integer v) { this.value = v; }
        public Integer v(){return value;}
    }
    public enum ASSET_DEPRECIATION_METHOD {
        all(1),// "Tất cả",
        list(2); // "Danh sách"
        Integer value;
        ASSET_DEPRECIATION_METHOD(Integer v) { this.value = v; }
        public Integer v(){return value;}
    }

    public enum REPORT_TYPE{
        balance_sheet(1L),
        income_statement(2L),
        direct_cash_flow_statement(3L),
        indirect_cash_flow_statement(4L),
        trial_balance(5L);
        Long value;
        REPORT_TYPE(Long v) { this.value = v; }
        public Long v(){return value;}
    }
    public enum ITEM_TYPE_PRICE {
        average(2)  // Gia binh quan
        ,inout(3) // Nhap truoc xuat truoc
        ,specific(4) // dich danh
        ,none(5); // Khong tinh gia
        Integer value;
        ITEM_TYPE_PRICE(Integer v) { this.value = v; }
        public Integer v(){return value;}
    }

    public enum WORKFLOW_STATUS {
        draft(1)
        , waiting (2)
        , approved(3)
        , reject(4);
        Integer value;
        WORKFLOW_STATUS(Integer v){
            this.value = v;
        }
        public Integer v(){return value;}
    }

    public enum HISTORY_CHANGE_TYPE {
        add("ADD")
        , update ("UPDATE")
        , remove("REMOVE");
        String value;
        HISTORY_CHANGE_TYPE(String v){
            this.value = v;
        }
        public String v(){return value;}
    }

    public enum TREASURY_STATE {
        pending("PENDING")
        , partial ("PARTIAL")
        , overdue ("OVERDUE")
        , cancelled("CANCELLED")
        , paid("PAID");
        String value;
        TREASURY_STATE(String v){
            this.value = v;
        }
        public String v(){return value;}
    }

    public enum TREASURY_TRANSACTION_TYPE {
        principal("PRINCIPAL", "Gốc")
        , interest ("INTEREST", "Lãi")
        , fee ("FEE", "Phí")
        , penalty("PENALTY", "Phạt")
        , disbursement("DISBURSEMENT", "Giải ngân");
        String value;
        String label;
        TREASURY_TRANSACTION_TYPE(String v, String label){
            this.value = v;
            this.label = label;
        }
        public String v(){return value;}
        public String label(){return label;}

        // Nhãn hiển thị Việt hoá theo value ("PRINCIPAL"/"INTEREST"/...) - trả về value gốc nếu không
        // khớp type nào. Mirror TREASURY_TRANSACTION_STATE#labelOf.
        public static String labelOf(String value){
            for (TREASURY_TRANSACTION_TYPE t : values()){
                if (t.value.equals(value)) return t.label;
            }
            return value;
        }
    }

    public enum CAL_INTEREST_METHOD {
        simple("SIMPLE") // Lai don
        , compound ("COMPOUND"); // Lai kep
        String value;
        CAL_INTEREST_METHOD(String v){
            this.value = v;
        }
        public String v(){return value;}
    }

    public enum INTEREST_TYPE {
        fixed("FIXED")
        , floating ("FLOATING");
        String value;
        INTEREST_TYPE(String v){
            this.value = v;
        }
        public String v(){return value;}
    }

    public enum TREASURY_TRANSACTION_STATE {
        pending("PENDING", "Chưa thanh toán")
        , paid ("PAID", "Đã thanh toán")
        , partial("PARTIAL", "Thanh toán một phần")
        , overdue("OVERDUE", "Quá hạn")
        , cancelled("CANCELLED", "Đã hủy");
        String value;
        String label;
        TREASURY_TRANSACTION_STATE(String v, String label){
            this.value = v;
            this.label = label;
        }
        public String v(){return value;}
        public String label(){return label;}

        public static String labelOf(String value){
            for (TREASURY_TRANSACTION_STATE s : values()){
                if (s.value.equals(value)) return s.label;
            }
            return value;
        }
    }

    public enum TRANSACTION_PAYMENT_HISTORY_STATE {
        draft("DRAFT")
        , active ("ACTIVE");
        String value;
        TRANSACTION_PAYMENT_HISTORY_STATE(String v){
            this.value = v;
        }
        public String v(){return value;}
    }

    public enum COMMON_ERR_TYPE {
        create_transaction_batch("CREATE_TRANSACTION_BATCH"),
        finish_request_treasury_profile("FINISH_REQUEST_TREASURY_PROFILE"),
        finish_request_treasury_header("FINISH_REQUEST_TREASURY_HEADER"),
        finish_request_treasury_payment("FINISH_REQUEST_TREASURY_PAYMENT"),
        finish_request_treasury_transaction("FINISH_REQUEST_TREASURY_TRANSACTION");
        String value;
        COMMON_ERR_TYPE(String v){
            this.value = v;
        }
        public String v(){return value;}
    }

    public enum SYNC_TRANSACTION_STATE {
        pending("PENDING")
        , success ("SUCCESS")
        , processing ("PROCESSING");
        String value;
        SYNC_TRANSACTION_STATE(String v){
            this.value = v;
        }
        public String v(){return value;}
    }

    public enum FIELD_TYPE {
        code("CODE"),// "code",
        document_number("DOCUMENT_NUMBER"); // "document number"
        String value;
        FIELD_TYPE(String v) { this.value = v; }
        public String v(){return value;}
    }

    public enum PROFILE_TYPE {
        LOAN("LOAN"), // vay
        DEPOSIT("DEPOSIT"), // tien gui
        CAPITAL_CONTRIBUTION("CAPITAL_CONTRIBUTION"), // gop von
        CAPITAL_CONTRIBUTION_RECEIVED("CAPITAL_CONTRIBUTION_RECEIVED"); // nhan von gop
        private final String value;
        PROFILE_TYPE(String v) {this.value = v;}
        public String v() {return value;}
    }

    public enum INVESTMENT_TYPE {
        SUBSIDIARY("SUBSIDIARY"),                       // Công ty con
        JOINT_VENTURE_ASSOCIATE("JOINT_VENTURE_ASSOCIATE"), // Liên doanh, liên kết
        OTHER_INVESTMENT("OTHER_INVESTMENT");           // Đầu tư khác
        private final String value;
        INVESTMENT_TYPE(String v) {this.value = v;}
        public String v() {return value;}
    }

}