package com.xdp.erp.accounting.new_feature.constant;

import com.xdp.lib.utils.BusinessState;
import com.xdp.lib.utils.Constants;
import lombok.Getter;

public class ApplicationConstant extends Constants {

    public static final String APPLICATION = "erp-accounting-service";

    @Getter
    public enum ValidationCode implements BusinessState {
        // Common Data
        data_not_found("0001", "common.data.not_found", "common.data.not_found"),
        data_save_error("0004", "common.data.save.error", "common.data.save.error"),

        // Cashflow Forecast & Indicator Validation Codes (5000 - 5099)
        cashflow_forecast_not_found("5001", "cashflow.forecast.not_found", "cashflow.forecast.not_found"),
        cashflow_forecast_period_already_exists("5002", "cashflow.forecast.period_already_exists", "cashflow.forecast.period_already_exists"),
        cashflow_forecast_detail_type_not_found("5003", "cashflow.forecast.detail_type_not_found", "cashflow.forecast.detail_type_not_found"),
        cashflow_forecast_export_not_found_data("5004", "cashflow.forecast.export_not_found_data", "cashflow.forecast.export_not_found_data"),
        cashflow_forecast_export_error("5005", "cashflow.forecast.export_error", "cashflow.forecast.export_error"),
        cashflow_forecast_indicator_not_found("5006", "cashflow.forecast.indicator_not_found", "cashflow.forecast.indicator_not_found"),
        cashflow_forecast_source_period_empty("5007", "cashflow.forecast.source_period_empty", "cashflow.forecast.source_period_empty"),
        cashflow_forecast_target_period_already_configured("5008", "cashflow.forecast.target_period_already_configured", "cashflow.forecast.target_period_already_configured"),
        cashflow_forecast_invalid_formula("5009", "cashflow.forecast.invalid_formula", "cashflow.forecast.invalid_formula"),
        cashflow_forecast_outside_fiscal_year("5010", "cashflow.forecast.outside_fiscal_year", "cashflow.forecast.outside_fiscal_year"),
        cashflow_forecast_date_range_required("5011", "cashflow.forecast.date_range_required", "cashflow.forecast.date_range_required"),
        cashflow_forecast_start_date_after_end_date("5012", "cashflow.forecast.start_date_after_end_date", "cashflow.forecast.start_date_after_end_date"),
        cashflow_forecast_indicator_code_required("5013", "cashflow.forecast.indicator_code_required", "cashflow.forecast.indicator_code_required"),
        cashflow_forecast_indicator_name_required("5014", "cashflow.forecast.indicator_name_required", "cashflow.forecast.indicator_name_required"),
        cashflow_forecast_duplicate_indicator_code("5015", "cashflow.forecast.duplicate_indicator_code", "cashflow.forecast.duplicate_indicator_code"),
        cashflow_forecast_summary_require_operation("5016", "cashflow.forecast.summary_require_operation", "cashflow.forecast.summary_require_operation"),
        cashflow_forecast_nature_method_mismatch("5017", "cashflow.forecast.nature_method_mismatch", "cashflow.forecast.nature_method_mismatch"),
        cashflow_forecast_circular_dependency("5018", "cashflow.forecast.circular_dependency", "cashflow.forecast.circular_dependency"),
        cashflow_forecast_duplicate_cashflow_type("5019", "cashflow.forecast.duplicate_cashflow_type", "cashflow.forecast.duplicate_cashflow_type");

        String code;
        String title;
        String msg;

        ValidationCode(String code, String title, String msg) {
            this.code = code;
            this.msg = msg;
            this.title = title;
        }

        ValidationCode(String msg) {
            this.msg = msg;
        }
    }

}
