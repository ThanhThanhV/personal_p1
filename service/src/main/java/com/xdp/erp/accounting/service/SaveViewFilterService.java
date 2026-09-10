package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.SaveViewFilterDTO;
import com.xdp.erp.accounting.model.SaveViewFilter;
import com.xdp.erp.accounting.repo.SaveViewFilterRepo;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapperUtils;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import com.xdp.erp.accounting.utils.Constants;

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
            throw new BusinessException(Constants.ValidationCode.save_view_not_found);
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
            throw new BusinessException(Constants.ValidationCode.save_view_not_found);
        }
        saveViewFilterRepo.delete(saveView);
    }

    public SaveViewFilter getById(Long cid, String uid, Long id) {
        var saveView = saveViewFilterRepo.findByCompanyIdAndId(cid, id).orElse(new SaveViewFilter());
        if(saveView.isNew()){
            throw new BusinessException(Constants.ValidationCode.save_view_not_found);
        }
        return saveView;
    }

    public List<SaveViewFilter> getAll(Long cid, String uid , Long moduleId , Integer screenType) {
        return saveViewFilterRepo.findAllByCompanyIdAndCreateByAndScreenTypeAndModuleId(cid, uid , screenType , moduleId);
    }

}
