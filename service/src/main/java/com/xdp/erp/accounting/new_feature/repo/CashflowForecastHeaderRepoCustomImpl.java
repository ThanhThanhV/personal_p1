package com.xdp.erp.accounting.new_feature.repo;

import com.xdp.erp.accounting.new_feature.dto.request.CashflowForecastFilterReq;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastHeader;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
public class CashflowForecastHeaderRepoCustomImpl implements CashflowForecastHeaderRepoCustom {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public Page<CashflowForecastHeader> search(CashflowForecastFilterReq filter, Pageable pageable) {
        StringBuilder whereClause = new StringBuilder(" WHERE 1=1 ");
        Map<String, Object> params = new HashMap<>();

        if (filter.getCid() != null) {
            whereClause.append(" AND h.companyId = :cid ");
            params.put("cid", filter.getCid());
        }

        if (StringUtils.hasText(filter.getPeriodType())) {
            whereClause.append(" AND h.periodType = :periodType ");
            params.put("periodType", filter.getPeriodType().trim());
        }

        if (StringUtils.hasText(filter.getForecastPeriod())) {
            whereClause.append(" AND (h.forecastPeriod = :forecastPeriod OR LOWER(h.forecastPeriod) LIKE LOWER(:forecastPeriodLike)) ");
            params.put("forecastPeriod", filter.getForecastPeriod().trim());
            params.put("forecastPeriodLike", "%" + filter.getForecastPeriod().trim() + "%");
        }

        if (filter.getFromDate() != null) {
            whereClause.append(" AND h.startDate >= :fromDate ");
            params.put("fromDate", filter.getFromDate());
        }

        if (filter.getToDate() != null) {
            whereClause.append(" AND h.endDate <= :toDate ");
            params.put("toDate", filter.getToDate());
        }

        if (StringUtils.hasText(filter.getKeyword())) {
            whereClause.append(" AND (LOWER(h.description) LIKE LOWER(:keyword) OR LOWER(h.forecastPeriod) LIKE LOWER(:keyword)) ");
            params.put("keyword", "%" + filter.getKeyword().trim() + "%");
        }

        if (filter.getStatus() != null) {
            whereClause.append(" AND h.status = :status ");
            params.put("status", filter.getStatus());
        }

        // Count Query
        String countJpql = "SELECT COUNT(h) FROM CashflowForecastHeader h " + whereClause;
        TypedQuery<Long> countQuery = entityManager.createQuery(countJpql, Long.class);
        params.forEach(countQuery::setParameter);
        Long total = countQuery.getSingleResult();

        if (total == null || total == 0L) {
            return new PageImpl<>(Collections.emptyList(), pageable, 0L);
        }

        // Select Query
        String selectJpql = "SELECT h FROM CashflowForecastHeader h " + whereClause + " ORDER BY h.startDate DESC ";
        TypedQuery<CashflowForecastHeader> query = entityManager.createQuery(selectJpql, CashflowForecastHeader.class);
        params.forEach(query::setParameter);

        if (pageable != null && pageable.isPaged()) {
            query.setFirstResult((int) pageable.getOffset());
            query.setMaxResults(pageable.getPageSize());
        }

        List<CashflowForecastHeader> content = query.getResultList();
        return new PageImpl<>(content, pageable != null ? pageable : Pageable.unpaged(), total);
    }
}
