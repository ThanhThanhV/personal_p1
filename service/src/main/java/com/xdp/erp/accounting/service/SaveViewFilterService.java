package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.SaveViewFilterDTO;
import com.xdp.erp.accounting.model.SaveViewFilter;
import com.xdp.erp.accounting.repo.SaveViewFilterRepo;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapperUtils;
import lombok.AllArgsConstructor;
import org.camunda.feel.syntaxtree.In;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
@AllArgsConstructor
public class SaveViewFilterService {
    private final SaveViewFilterRepo saveViewFilterRepo;

    public SaveViewFilter create(Long cid, String uid, SaveViewFilterDTO dto) {
        var saveView = new SaveViewFilter();
        saveView = saveView.of(cid , uid , dto);
        return saveViewFilterRepo.save(saveView);
    }

    public SaveViewFilter update(Long cid, String uid, SaveViewFilterDTO dto) {
        var saveView = saveViewFilterRepo.findByCompanyIdAndId(cid, dto.getId()).orElse(new SaveViewFilter());
        if(saveView.isNew()){
            throw new BusinessException("Không tìm thấy bản ghi save view");
        }
        MapperUtils.map(dto, saveView);
        saveView.setCompanyId(cid);
        saveView.setCreateBy(uid);
        saveView.setUpdateBy(uid);
        return saveViewFilterRepo.save(saveView);
    }

    public void delete(Long cid, String uid, Long id) {
        var saveView = saveViewFilterRepo.findByCompanyIdAndId(cid, id).orElse(new SaveViewFilter());
        if(saveView.isNew()){
            throw new BusinessException("Không tìm thấy bản ghi save view");
        }
        saveViewFilterRepo.delete(saveView);
    }

    public SaveViewFilter getById(Long cid, String uid, Long id) {
        var saveView = saveViewFilterRepo.findByCompanyIdAndId(cid, id).orElse(new SaveViewFilter());
        if(saveView.isNew()){
            throw new BusinessException("Không tìm thấy bản ghi save view");
        }
        return saveView;
    }

    public List<SaveViewFilter> getAll(Long cid, String uid , Long moduleId , Integer screenType) {
        return saveViewFilterRepo.findAllByCompanyIdAndCreateByAndScreenTypeAndModuleId(cid, uid , screenType , moduleId);
    }

}
