package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.*;
import com.xdp.erp.accounting.model.Inventory;
import com.xdp.erp.accounting.model.InventoryCommittee;
import com.xdp.erp.accounting.model.InventoryDetails;
import com.xdp.erp.accounting.repo.InventoryComitteeRepository;
import com.xdp.erp.accounting.repo.InventoryDetailsRepository;
import com.xdp.erp.accounting.repo.InventoryRepository;
import com.xdp.lib.exceptions.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class InventoryService {

    private final InventoryRepository inventoryRepository;
    private final InventoryDetailsRepository inventoryDetailsRepository;
    private final InventoryComitteeRepository inventoryComitteeRepository;
    public Inventory create(Long cid, String uid, InventoryDTO inventoryDTO) {
        Optional<Inventory> checkExist = inventoryRepository.findByNameAndCompanyId(inventoryDTO.getName(), cid);

        if(checkExist.isPresent()){
            throw new BusinessException("Inventory name exist: " + inventoryDTO.getName());
        }
        Inventory inventory = Inventory.of(cid, uid, inventoryDTO);
        Inventory inventorySave = inventoryRepository.save(inventory);

        List<InventoryDetails> inventoryDetailList = new ArrayList<>();
        for(InventoryDetailDTO inventoryDetailDTO : inventoryDTO.getInventoryDetailList()){
            InventoryDetails inventoryDetails = InventoryDetails.of(cid,uid,inventoryDetailDTO, inventorySave.getId());
            inventoryDetailList.add(inventoryDetails);
        }

        List<InventoryCommittee> inventoryComitteeList = new ArrayList<>();
        for(InventoryCommitteeDTO inventoryCommitteeDTO : inventoryDTO.getInventoryCommitteeList()){
            InventoryCommittee inventoryCommittee = InventoryCommittee.of(cid,uid,inventoryCommitteeDTO, inventorySave.getId());
            inventoryComitteeList.add(inventoryCommittee);
        }

        List<InventoryDetails> inventoryDetailsListsave = inventoryDetailsRepository.saveAll(inventoryDetailList);
        List<InventoryCommittee> InventoryCommitteeListSave = inventoryComitteeRepository.saveAll(inventoryComitteeList);
        return inventorySave;
    }

    public Inventory update(Long cid, String uid, Long id, InventoryDTO inventoryDTO) {
        // Kiểm tra sự tồn tại của inventory
        Inventory inventory = inventoryRepository.findByCompanyIdAndId(cid, id)
                .orElseThrow( ()-> new BusinessException("Not found inventory with id: " + id));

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
        List<InventoryCommittee> existingInventoryCommittee = inventoryComitteeRepository.findAllByInventoryIdAndCompanyId(inventoryId, cid);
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
        return inventoryRepository.filter(cid,query, request.getInventoryPeriod(), pageable);
    }

//    public Page<InventoryDetailDTO> filterInventoryDetails(Long cid, String uid, InventoryDetailsFilterDTO request){
//        List<Long> organizationId = (request.getOrganizationId() != null && !request.getOrganizationId().isEmpty())
//                ? request.getOrganizationId()
//                : null;
//        List<Long> companyId;             //Don vi kinh doanh
//         List<Long> managermentId;
//
//
//    }






}
