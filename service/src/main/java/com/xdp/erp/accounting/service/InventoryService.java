package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.*;
import com.xdp.erp.accounting.model.Inventory;
import com.xdp.erp.accounting.model.InventoryCommittee;
import com.xdp.erp.accounting.model.InventoryDetails;
import com.xdp.erp.accounting.repo.InventoryComitteeRepository;
import com.xdp.erp.accounting.repo.InventoryDetailsRepository;
import com.xdp.erp.accounting.repo.InventoryRepository;

import com.xdp.erp.accounting.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import lombok.RequiredArgsConstructor;

import static com.xdp.erp.accounting.utils.ErrorUtil.errorMessage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class InventoryService {

    private final InventoryRepository inventoryRepository;
    private final InventoryDetailsRepository inventoryDetailsRepository;
    private final InventoryComitteeRepository inventoryComitteeRepository;
    public Inventory create(Long cid, String uid, InventoryDTO inventoryDTO) {
        Optional<Inventory> checkExist = inventoryRepository.findByNameAndCompanyId(inventoryDTO.getName(), cid);

        if(checkExist.isPresent()){
            throw new BusinessException(errorMessage("inventory-name-duplicate", inventoryDTO.getName()));
        }
        Inventory inventory = new Inventory();
        inventory.setInventoryPeriod(inventoryDTO.getInventoryPeriod());
        inventory.setName(inventoryDTO.getName());
        inventory.setCompanyId(cid);
        inventory.setCreateBy(uid);
        Inventory inventorySave = inventoryRepository.save(inventory);

        List<InventoryDetails> inventoryDetailList = new ArrayList<>();
        for(InventoryDetailDTO itemDto : inventoryDTO.getInventoryDetailList()){
            InventoryDetails inventoryDetails = InventoryDetails.builder()
//                    .id(id == null ? null : id)
                    .assetId(itemDto.getAssetId())
                    .assetAccountId(itemDto.getAssetAccountId())
                    .quantityInventory(itemDto.getQuantityInventory())
                    .initialValueInventory(itemDto.getInitialValueInventory())
                    .currentValueInventory(itemDto.getCurrentValueInventory())
                    .quantityDifference(itemDto.getQuantityDifference())
                    .initialValueDifference(itemDto.getInitialValueDifference())
                    .currentValueDifference(itemDto.getCurrentValueDifference())
                    .inventoryId(inventorySave.getId())
                    .createBy(uid)
                    .updateBy(uid)
                    .note(itemDto.getNote())
                    .organizationId(itemDto.getOrganizationId())       //Bo phan su dung
                    .companyCodeId(itemDto.getCompanyCodeId())            //Don vi kinh doanh
                    .managermentId(itemDto.getManagermentId())
                    .companyId(cid)
                    .build();
            inventoryDetailList.add(inventoryDetails);
        }

        List<InventoryCommittee> inventoryComitteeList = new ArrayList<>();
        for(InventoryCommitteeDTO itemDto : inventoryDTO.getInventoryCommitteeList()){
            InventoryCommittee inventoryCommittee = InventoryCommittee.builder()
//                    .id(id == null ? null : itemDto.getId())
                    .companyId(cid)
                    .createBy(uid)
                    .updateBy(uid)
                    .name(itemDto.getName())
                    .position(itemDto.getPosition())
                    .representative(itemDto.getRepresentative())
                    .role(itemDto.getRole())
                    .inventoryId(inventorySave.getId())
                    .build();
            inventoryComitteeList.add(inventoryCommittee);
        }

        List<InventoryDetails> inventoryDetailsListsave = inventoryDetailsRepository.saveAll(inventoryDetailList);
        List<InventoryCommittee> InventoryCommitteeListSave = inventoryComitteeRepository.saveAll(inventoryComitteeList);
        return inventorySave;
    }

    public Inventory update(Long cid, String uid, InventoryDTO inventoryDTO) {
        // Kiểm tra sự tồn tại của inventory
        Inventory inventory = inventoryRepository.findByCompanyIdAndId(cid, inventoryDTO.getId())
                .orElseThrow( ()-> new BusinessException(errorMessage("inventory-not-found-by-id", inventoryDTO.getId())));

        // Cập nhật thông tin của inventory
        inventory.setInventoryPeriod(inventoryDTO.getInventoryPeriod());
        inventory = inventoryRepository.save(inventory);

        // Lấy danh sách chi tiết inventory hiện tại từ DB
        List<InventoryDetails> existingInventoryDetails = inventoryDetailsRepository.findAllByInventoryIdAndCompanyIdAndStatus(inventory.getId(), cid, 1);
        List<InventoryDetailDTO> newInventoryDetails = inventoryDTO.getInventoryDetailList();

        Long inventoryId = inventory.getId();
        List<InventoryDetails> updateInventoryDetail = new ArrayList<>();

        // Xử lý các chi tiết inventory mới và cập nhật các chi tiết cũ
        newInventoryDetails.forEach(newDetail -> {
            InventoryDetails existingDetail = existingInventoryDetails.stream()
                    .filter(detail -> detail.getId() != null && detail.getId().equals(newDetail.getId()))
                    .findFirst()
                    .orElse(null);

            if (existingDetail != null) {
                existingDetail.setQuantityInventory(newDetail.getQuantityInventory());
                existingDetail.setInitialValueInventory(newDetail.getInitialValueInventory());
                existingDetail.setCurrentValueInventory(newDetail.getCurrentValueInventory());
                existingDetail.setQuantityDifference(newDetail.getQuantityDifference());
                existingDetail.setInitialValueDifference(newDetail.getInitialValueDifference());
                existingDetail.setCurrentValueDifference(newDetail.getCurrentValueDifference());
                updateInventoryDetail.add(existingDetail);
            } else {
                InventoryDetails inventoryDetails = InventoryDetails.of(cid, uid, newDetail, inventoryId);
                updateInventoryDetail.add(inventoryDetails);
            }
        });

        // Xóa các chi tiết không còn trong danh sách mới
        existingInventoryDetails.stream()
                .filter(existingDetail -> newInventoryDetails.stream()
                        .noneMatch(newDetail -> newDetail.getId() != null && newDetail.getId().equals(existingDetail.getId())))
                .forEach(detail -> {
                    detail.setStatus(0); // Đánh dấu chi tiết là không còn sử dụng
                    updateInventoryDetail.add(detail);
                });

        // Lưu tất cả các chi tiết đã cập nhật hoặc thêm mới
        inventoryDetailsRepository.saveAll(updateInventoryDetail);

        // Cập nhật thông tin InventoryCommittee tương tự
        List<InventoryCommitteeDTO> newInventoryCommitteeList = inventoryDTO.getInventoryCommitteeList();
        List<InventoryCommittee> existingInventoryCommittee = inventoryComitteeRepository.findAllByInventoryIdAndCompanyIdAndStatus(inventoryId, cid, 1);
        List<InventoryCommittee> updateInventoryCommittee = new ArrayList<>();

        newInventoryCommitteeList.forEach(newCommittee -> {
            InventoryCommittee existingCommittee = existingInventoryCommittee.stream()
                    .filter(committee -> committee.getId() != null && committee.getId().equals(newCommittee.getId()))
                    .findFirst()
                    .orElse(null);

            if (existingCommittee != null) {
                existingCommittee.setName(newCommittee.getName());
                existingCommittee.setPosition(newCommittee.getPosition());
                existingCommittee.setInventoryId(inventoryId);
                existingCommittee.setRepresentative(newCommittee.getRepresentative());
                updateInventoryCommittee.add(existingCommittee);
            } else {
                InventoryCommittee inventoryCommittee = InventoryCommittee.of(cid, uid, newCommittee, inventoryId);
                updateInventoryCommittee.add(inventoryCommittee);
            }
        });

        // Xóa các inventory committee không còn trong danh sách mới
        existingInventoryCommittee.stream()
                .filter(existingCommittee -> newInventoryCommitteeList.stream()
                        .noneMatch(newCommittee -> newCommittee.getId() != null && newCommittee.getId().equals(existingCommittee.getId())))
                .forEach(committee -> {
                    committee.setStatus(0); // Đánh dấu committee là không còn sử dụng
                    updateInventoryCommittee.add(committee);
                });

        // Lưu tất cả các committee đã cập nhật hoặc thêm mới
        inventoryComitteeRepository.saveAll(updateInventoryCommittee);

        return inventory;
    }

    public Page<Inventory> filterInventory(Long cid, String uid, InventoryFilterDTO request, Pageable pageable){
        String query = (request.getQuery() == null || "".equals(request.getQuery())) ? null : request.getQuery();
        Instant inventoryPeriod = (request.getInventoryPeriod() == null || "".equals(request.getInventoryPeriod())) ? null : request.getInventoryPeriod();

        return inventoryRepository.filter(cid,query, inventoryPeriod, Constants.ENTITY_ACTIVE, pageable);
    }

//    public Page<InventoryDetailDTO> filterInventoryDetails(Long cid, String uid, InventoryDetailsFilterDTO request, Pageable pageable) {
//        // Handle organization IDs
//        List<Long> organizationId = (request.getOrganizationId() != null && !request.getOrganizationId().isEmpty())
//                ? request.getOrganizationId()
//                : null;
//
//        // Handle company IDs (business units)
//        List<Long> companyCodeId = (request.getCompanyCodeId() != null && !request.getCompanyCodeId().isEmpty())
//                ? request.getCompanyCodeId()
//                : null;
//
//        // Handle management IDs
//        List<Long> managementId = (request.getManagermentId() != null && !request.getManagermentId().isEmpty())
//                ? request.getManagermentId()
//                : null;
//
//        // Query repository to fetch inventory details based on filters
//        Page<InventoryDetails> inventoryDetailsPage = inventoryDetailsRepository.filter(
//                organizationId,
//                companyCodeId,
//                managementId,
//                cid,
//                pageable
//        );
//
//        // Map InventoryDetails to InventoryDetailDTO using the toDTO method
//        return inventoryDetailsPage.map(InventoryDetails::toDTO);
//    }

    public InventoryDTO getDetails(Long cid, String uid, Long id, InventoryDetailsFilterDTO request){
            Inventory inventory = inventoryRepository.findById(id)
                    .orElseThrow( ()-> new BusinessException(errorMessage("inventory-not-found-by-id", id)));
        List<InventoryDetails> inventoryDetailsList = new ArrayList<>();
        if(request.getCompanyCodeId().isEmpty() && request.getOrganizationId().isEmpty() && request.getManagermentId().isEmpty()) {

            inventoryDetailsList = inventoryDetailsRepository.findAllByInventoryIdAndCompanyIdAndStatus(inventory.getId(), cid, 1);
        }else{
            List<Long> organizationId = (request.getOrganizationId() != null && !request.getOrganizationId().isEmpty())
                    ? request.getOrganizationId()
                    : null;

            // Handle company IDs (business units)
            List<Long> companyCodeId = (request.getCompanyCodeId() != null && !request.getCompanyCodeId().isEmpty())
                    ? request.getCompanyCodeId()
                    : null;

            // Handle management IDs
            List<Long> managementId = (request.getManagermentId() != null && !request.getManagermentId().isEmpty())
                    ? request.getManagermentId()
                    : null;

            // Query repository to fetch inventory details based on filters
            inventoryDetailsList = inventoryDetailsRepository.filter(
                    organizationId,
                    companyCodeId,
                    managementId,
                    cid,
                    inventory.getId()
            );

        }


            List<InventoryCommittee> inventoryCommitteeList = inventoryComitteeRepository.findAllByInventoryIdAndCompanyIdAndStatus(inventory.getId(), cid, 1);

            List<InventoryDetailDTO> inventoryDetailDTOList = inventoryDetailsList.stream()
                    .map(InventoryDetails::toDTO)
                    .collect(Collectors.toList());

            List<InventoryCommitteeDTO> inventoryCommitteeDTOList = inventoryCommitteeList.stream()
                    .map(InventoryCommittee::toDTO)
                    .collect(Collectors.toList());

            InventoryDTO inventoryDTO = inventory.mapDTO(cid, uid, inventory);
            inventoryDTO.setInventoryDetailList(inventoryDetailDTOList);
            inventoryDTO.setInventoryCommitteeList(inventoryCommitteeDTOList);



            return inventoryDTO;
            // Handle organization IDs


    }

    public List<InventoryDTO> getAll(Long cid, String uid) {
        List<Inventory> inventoryList = inventoryRepository.findAllByCompanyIdAndStatus(cid, 1);
        return inventoryList.stream()
                .map(item -> Inventory.mapDTO(cid, uid, item))
                .collect(Collectors.toList());
    }

    public String delete(Long companyId, String uid, List<Long> ids){
        List<Inventory> inventoryList = inventoryRepository.findAllByIdInAndCompanyId(ids, companyId);
        if(!inventoryList.isEmpty()){
            for(Inventory inventory : inventoryList){
                inventory.setStatus(0);
            }
        }
        inventoryRepository.saveAll(inventoryList);
        return "success";
    }

    public Inventory createHcm(Long cid, String uid, InventoryDTO inventoryDTO) {
        Optional<Inventory> checkExist = inventoryRepository.findByNameAndCompanyId(inventoryDTO.getName(), cid);

        if(checkExist.isPresent()){
            throw new BusinessException(errorMessage("inventory-name-duplicate", inventoryDTO.getName()));
        }
        Inventory inventory = new Inventory();
        inventory.setInventoryPeriod(inventoryDTO.getInventoryPeriod());
        inventory.setName(inventoryDTO.getName());
        inventory.setApplication("HCM");
        inventory.setCompanyId(cid);
        inventory.setCreateBy(uid);
        Inventory inventorySave = inventoryRepository.save(inventory);

        List<InventoryDetails> inventoryDetailList = new ArrayList<>();
        for(InventoryDetailDTO itemDto : inventoryDTO.getInventoryDetailList()){
            InventoryDetails inventoryDetails = InventoryDetails.builder()
//                    .id(id == null ? null : id)
                    .assetId(itemDto.getAssetId())
                    .assetAccountId(itemDto.getAssetAccountId())
                    .quantityInventory(itemDto.getQuantityInventory())
                    .initialValueInventory(itemDto.getInitialValueInventory())
                    .currentValueInventory(itemDto.getCurrentValueInventory())
                    .quantityDifference(itemDto.getQuantityDifference())
                    .initialValueDifference(itemDto.getInitialValueDifference())
                    .currentValueDifference(itemDto.getCurrentValueDifference())
                    .inventoryId(inventorySave.getId())
                    .createBy(uid)
                    .updateBy(uid)
                    .note(itemDto.getNote())
                    .organizationId(itemDto.getOrganizationId())       //Bo phan su dung
                    .companyCodeId(itemDto.getCompanyCodeId())            //Don vi kinh doanh
                    .managermentId(itemDto.getManagermentId())
                    .companyId(cid)
                    .application("HCM")
                    .build();
            inventoryDetailList.add(inventoryDetails);
        }

        List<InventoryCommittee> inventoryComitteeList = new ArrayList<>();
        for(InventoryCommitteeDTO itemDto : inventoryDTO.getInventoryCommitteeList()){
            InventoryCommittee inventoryCommittee = InventoryCommittee.builder()
//                    .id(id == null ? null : itemDto.getId())
                    .companyId(cid)
                    .createBy(uid)
                    .updateBy(uid)
                    .name(itemDto.getName())
                    .position(itemDto.getPosition())
                    .representative(itemDto.getRepresentative())
                    .role(itemDto.getRole())
                    .inventoryId(inventorySave.getId())
                    .application("HCM")
                    .build();
            inventoryComitteeList.add(inventoryCommittee);
        }

        List<InventoryDetails> inventoryDetailsListsave = inventoryDetailsRepository.saveAll(inventoryDetailList);
        List<InventoryCommittee> InventoryCommitteeListSave = inventoryComitteeRepository.saveAll(inventoryComitteeList);
        return inventorySave;
    }
}
