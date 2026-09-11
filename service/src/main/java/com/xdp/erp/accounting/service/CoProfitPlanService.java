package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.CoProfitPlanDTO;
import com.xdp.erp.accounting.dto.CoProfitPlanDetailDTO;
import com.xdp.erp.accounting.model.CoProfitPlan;
import com.xdp.erp.accounting.model.CoProfitPlanDetail;
import com.xdp.erp.accounting.repo.CoProfitPlanDetailRepo;
import com.xdp.erp.accounting.repo.CoProfitPlanRepo;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.Constants;
import com.xdp.lib.utils.MapUtils;
import com.xdp.lib.utils.MapperUtils;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Transactional
@Slf4j
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class CoProfitPlanService {
    static Logger LOGGER = LoggerFactory.getLogger(CoProfitPlanService.class);

    CoProfitPlanRepo repo;
    CoProfitPlanDetailRepo detailRepo;
    static Integer STATUS_ACTIVE = 1;
    static Integer STATUS_INACTIVE = 0;

    public void valid(CoProfitPlanDTO request) {
        if (StringUtils.isEmpty(request.getPlanCode())) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.invalid_code);
        }
    }

    public CoProfitPlanDTO create(Long cid, String uid, CoProfitPlanDTO request) {
        try {
            //generate code
            valid(request);

            Integer countCode = repo.findByCompanyIdAndCodeAndStatus(cid, request.getPlanCode(), STATUS_ACTIVE);
            if (countCode > 0) {
                throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.coprofitplan_code_existed);
            }
            boolean exists = repo.existsByCompanyIdAndSegmentValueIdAndPeriodIdAndReportIdAndStatus(
                    cid,
                    request.getSegmentValueId(),
                    request.getPeriodId(),
                    request.getReportId(),
                    Constants.ENTITY_ACTIVE
            );

            if (exists && (request.getId() == null)) {
                throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.coprofitplan_object_existed);
            }

            CoProfitPlan coProfitPlan = MapperUtils.map(request, CoProfitPlan.class);
            coProfitPlan.setCompanyId(cid);
            coProfitPlan.setCreateBy(uid);
            coProfitPlan.setUpdateBy(uid);
            coProfitPlan.setStatus((request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus()));
            CoProfitPlan coProfitPlanSaved = repo.save(coProfitPlan);


            CoProfitPlanDTO coProfitPlanDTO = MapperUtils.map(coProfitPlanSaved, CoProfitPlanDTO.class);
            if (request.getCoProfitPlanDetailList() != null && !request.getCoProfitPlanDetailList().isEmpty()) {
                List<CoProfitPlanDetailDTO> grantedBomDetails = grantCoProfitPlanDetails(cid, uid, coProfitPlanSaved.getId(), request.getCoProfitPlanDetailList());
                coProfitPlanDTO.setCoProfitPlanDetailList(grantedBomDetails);
            }
            return coProfitPlanDTO;
        } catch (Exception e) {
            throw new BusinessException("coProfitPlan-create-failed", e.getMessage());
        }
    }

    public CoProfitPlanDTO update(Long cid, String uid, Long id, CoProfitPlanDTO request) throws Exception {
        valid(request);

        CoProfitPlan coProfitPlan = repo.findByCompanyIdAndId(cid, id);
        Integer countCoProfitPlanCode = repo.findByCompanyIdAndCodeAndStatus(cid, request.getPlanCode(), Constants.ENTITY_ACTIVE);
        if (!request.getPlanCode().equals(coProfitPlan.getPlanCode()) && countCoProfitPlanCode > 0) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.coprofitplan_code_not_existed);
        }
        boolean isDuplicate = repo.existsByCompanyIdAndSegmentValueIdAndPeriodIdAndReportIdAndStatusAndIdNot(
                cid,
                request.getSegmentValueId(),
                request.getPeriodId(),
                request.getReportId(),
                Constants.ENTITY_ACTIVE,
                id // loại trừ bản ghi hiện tại
        );

        if (isDuplicate) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.coprofitplan_object_existed);
        }
        BeanUtils.copyProperties(request, coProfitPlan, "companyId", "createBy", "createDate", "modifiedDate", "version", "id");
        coProfitPlan.setUpdateBy(uid);
        coProfitPlan.setStatus((request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus()));
        coProfitPlan = repo.save(coProfitPlan);

        CoProfitPlanDTO coProfitPlanDTO = MapperUtils.map(coProfitPlan, CoProfitPlanDTO.class);
        if (request.getCoProfitPlanDetailList() != null && !request.getCoProfitPlanDetailList().isEmpty()) {
            List<CoProfitPlanDetailDTO> grantedCoProfitPlanDetails = grantCoProfitPlanDetails(cid, uid, coProfitPlan.getId(), request.getCoProfitPlanDetailList());
            coProfitPlanDTO.setCoProfitPlanDetailList(grantedCoProfitPlanDetails);
        }
        return coProfitPlanDTO;

    }

    public Page<CoProfitPlanDTO> search(Long cid, String uid, Map<String, Object> payload, Pageable pageable) {
        String search = MapUtils.getQueryLikeParam(payload, "search");
        Integer status = MapUtils.getInteger(payload, "status", null);
        search = search.toLowerCase();
        if (status == null) {
            status = -1;
        }
        Page<CoProfitPlan> page = repo.search(cid, search, status, pageable);
        if (page == null) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.coprofitplan_not_existed);
        }
        List<CoProfitPlanDTO> result = new ArrayList<>();
        if (page.getContent() != null && !page.getContent().isEmpty()) {
            result = from(page.getContent());
        }

        return new PageImpl(result, page.getPageable(), page.getTotalElements());
    }

    public List<CoProfitPlanDTO> from(List<CoProfitPlan> objs) {
        return objs.stream().map(obj -> obj.toDTO()).collect(Collectors.toList());
    }

    public CoProfitPlanDTO getDetail(Long cid, String uid, Long id) {
        CoProfitPlan coProfitPlan = repo.findByCompanyIdAndId(cid, id);
        if (coProfitPlan == null) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.coprofitplan_not_existed);
        }
        CoProfitPlanDTO coProfitPlanDTO = MapperUtils.map(coProfitPlan, CoProfitPlanDTO.class);
        List<CoProfitPlanDetail> coProfitPlanDetails = detailRepo.listByCoProfitPlanIdAndCompanyId(cid, id, Constants.ENTITY_ACTIVE);
        if (coProfitPlanDetails != null && !coProfitPlanDetails.isEmpty()) {
            List<CoProfitPlanDetailDTO> coProfitPlanDTOs = MapperUtils.map(coProfitPlanDetails, CoProfitPlanDetailDTO.class);
            coProfitPlanDTO.setCoProfitPlanDetailList(coProfitPlanDTOs);
        }
        return coProfitPlanDTO;
    }

    public List<CoProfitPlanDTO> list(Long cid) {
        List<CoProfitPlan> coProfitPlans = repo.getAll(cid);
        if (coProfitPlans == null) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.coprofitplan_not_existed);
        }
        List<CoProfitPlanDTO> coProfitPlanDTOS = MapperUtils.map(coProfitPlans, CoProfitPlanDTO.class);

        return coProfitPlanDTOS;
    }

    public List<CoProfitPlanDetailDTO> grantCoProfitPlanDetails(Long cid, String uid, Long coProfitPlanId, List<CoProfitPlanDetailDTO> coProfitPlanDetailDTOs) throws Exception {
        List<CoProfitPlanDetailDTO> grantedCoProfitPlanDetails = new ArrayList<>();
        if (coProfitPlanDetailDTOs != null && !coProfitPlanDetailDTOs.isEmpty()) {
            //validate coProfitPlanDetai details if they are existed

            List<CoProfitPlanDetail> currentProfitPlanDetails = detailRepo.listByCoProfitPlanIdAndCompanyId(cid, coProfitPlanId, Constants.ENTITY_ACTIVE);
            Map<String, CoProfitPlanDetail> currentProfitPlanDetailMap = new HashMap<>();
            if (currentProfitPlanDetails != null && !currentProfitPlanDetails.isEmpty()) {
                currentProfitPlanDetails.forEach(x -> {
                    currentProfitPlanDetailMap.put(x.getProfitAnalysisReportId().toString(), x);
                });
            }
            List<CoProfitPlanDetail> updateCoProfitPlanDetails = new ArrayList<>();
            for (CoProfitPlanDetailDTO coProfitPlanDetailDTO : coProfitPlanDetailDTOs) {
                CoProfitPlanDetail coProfitPlanDetail = CoProfitPlanDetail.of(cid, uid, coProfitPlanId, coProfitPlanDetailDTO);
                if (currentProfitPlanDetailMap.containsKey(coProfitPlanDetail.getProfitAnalysisReportId().toString())) {
                    CoProfitPlanDetail currentCoProfitPlanDetail = currentProfitPlanDetailMap.get(coProfitPlanDetail.getProfitAnalysisReportId().toString());
                    BeanUtils.copyProperties(coProfitPlanDetail, currentCoProfitPlanDetail, "companyId", "createBy", "createDate", "modifiedDate", "version", "id");
                    currentCoProfitPlanDetail.setUpdateBy(uid);
                    updateCoProfitPlanDetails.add(currentCoProfitPlanDetail);
                    currentProfitPlanDetailMap.remove(coProfitPlanDetail.getProfitAnalysisReportId().toString());
                } else {
                    coProfitPlanDetail.setId(null);
                    updateCoProfitPlanDetails.add(coProfitPlanDetail);
                }
            }
            if (!currentProfitPlanDetailMap.isEmpty()) {
                detailRepo.deleteAll(currentProfitPlanDetailMap.values());
            }
            if (!updateCoProfitPlanDetails.isEmpty()) {
                updateCoProfitPlanDetails = detailRepo.saveAll(updateCoProfitPlanDetails);
                grantedCoProfitPlanDetails = MapperUtils.map(updateCoProfitPlanDetails, CoProfitPlanDetailDTO.class);
            }
        }
        return grantedCoProfitPlanDetails;
    }
}
