package com.xdp.erp.accounting.share.dto;

import com.xdp.cache.service.XdpCache;
import com.xdp.cache.service.XdpCacheManager;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.lib.utils.Constants;
import com.xdp.lib.utils.MapperUtils;
import com.xdp.lib.utils.StaticContextAccessor;
import io.vertx.core.json.JsonObject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import jakarta.transaction.Transactional;
import jakarta.validation.constraints.NotNull;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.query.NativeQuery;
import org.hibernate.transform.Transformers;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;

import java.io.Serializable;
import java.lang.reflect.ParameterizedType;
import java.util.*; 
import java.time.*;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Slf4j
public abstract class XDPBaseService<E extends XDPBasePersistModel, DTO extends XDPBaseDTO, ID extends Serializable, R extends XDPBaseRepo<E, ID>> {

    protected final XDPBaseRepo repository;
    protected Class<E> entityClass;
    protected Class<DTO> dtoClass;
    @Autowired
    protected EntityManager em;

    private XdpCache<String, Map<String, Object>> xdpCache;
    protected abstract String getCacheIdentity();
    protected abstract String getCacheDesc();
    protected abstract String getContext();


    public XdpCache<String, Map<String, Object>> getCache(){
        if (xdpCache == null) {
            //Push to XdpCacheManager
            XdpCacheManager cacheManager = StaticContextAccessor.getBean(XdpCacheManager.class);
            xdpCache = new XdpCache<>("access", 15L);
            StringBuilder stringBuilder = new StringBuilder();
            cacheManager.putCache(getCacheIdentity(), xdpCache);
        }

        return xdpCache;
    }

    public String buildCacheKey(Long cid, ID id){
        return cid + "#" + getContext() + "#" + id;
    }

    public void updateCache(Long cid, ID id, DTO dto){
        getCache().put(buildCacheKey(cid, id), JsonObject.mapFrom(dto).getMap());
    }

    public void releaseCache(Long cid, ID id){
        XdpCacheManager.clearCache(getCacheIdentity(), buildCacheKey(cid, id));
    }


    public void valid(Long cid, String uid, DTO dto, String action) throws Exception {

    }

    public void valid(Long cid, String requester, String action) throws Exception {

    }

    public XDPBaseService(R repository) {
        this.repository = repository;
        try {
            this.entityClass = (Class<E>) ((ParameterizedType) getClass().getGenericSuperclass()).getActualTypeArguments()[0];
            this.dtoClass = (Class<DTO>) ((ParameterizedType) getClass().getGenericSuperclass()).getActualTypeArguments()[1];
        } catch (Exception ex) {
            log.error(ex.getMessage());
        }
    }

    public XDPBaseService(R repository, Class<E> entityClass) {
        this.repository = repository;
        this.entityClass = entityClass;
    }



    @Transactional
    public DTO create(Long cid, String uid, DTO dto) throws Exception {

        valid(cid, uid, dto, Constants.CMD_CREATE);

        E entity= buildModel(dto);
        entity.setCreateBy(uid);
        entity.setUpdateBy(uid);
        entity.setCompanyId(cid);

        beforeCreate(cid, uid, entity);

        entity = (E) repository.save(entity);

        afterCreate(cid, uid, entity);

        return toDTO(entity);
    }

    protected void beforeCreate(Long cid, String uid, E entity) {
    }

    protected void afterCreate(Long cid, String uid, E entity) {
    }

    public E getById(Long cid, ID id) throws BusinessException {
        Optional<E> entity = repository.getIdByCompany(cid, id);
        if(entity.isEmpty()){
            throw new EntityNotFoundException(entityClass, id.toString());
        }

        return entity.get();
    }

    public DTO getByIdToDTO(Long cid, ID id) throws BusinessException {
        return toDTO(getById(cid, id));
    }

    public List<DTO> getByIdsToDTO(Long cid, List<ID> ids, Set<String> columns) throws BusinessException{
        List<Map<String, Object>> results = getByIds(cid, ids, columns);
        List<E> newResult = (List<E>) results.stream().map(m -> {
            return JsonObject.mapFrom(m).mapTo(entityClass);
        }).collect(Collectors.toList());
        return toDTOs(newResult);
    }

    public Map<String, Object> getById(Long cid, ID id, Set<String> columns) {
        List<ID> ids = new ArrayList<>();
        ids.add(id);
        List<Map<String, Object>> results = getByIds(cid, ids, columns);
        if (results != null && !results.isEmpty()) {
            return results.get(0);
        } else {
            return new HashMap<>();
        }
    }

    public List<Map<String, Object>> getByIds(Long cid, List ids, Set columns) {
        List results = new ArrayList();
        if (ids != null && !ids.isEmpty()) {
            StringBuffer sqlBuffer = new StringBuffer("select ");
            if (columns == null || columns.isEmpty()) {
                sqlBuffer.append(" e.* ");
            } else {
                columns.stream().forEach(column -> {
                    column = Pattern.compile("(?=\\p{Upper})").splitAsStream(column.toString()).map(item -> item.toLowerCase()).collect(Collectors.joining("_"));
                    sqlBuffer.append(" e.").append(column).append(",");
                });
                //remove end , character
                if (sqlBuffer.length() > 0)
                    sqlBuffer.setLength(sqlBuffer.length() - 1);
            }
            sqlBuffer.append(" from ");
            sqlBuffer.append("{h-schema}");
            String entityName = Pattern.compile("(?=\\p{Upper})").splitAsStream(entityClass.getSimpleName()).map(item -> item.toLowerCase()).collect(Collectors.joining("_"));
            sqlBuffer.append(entityName);
            sqlBuffer.append(" e where e.id in :ids");
            sqlBuffer.append(" and e.company_id = :company_id");
            sqlBuffer.append(" and e.status = 1");
            Query query = em.createNativeQuery(sqlBuffer.toString());
            query.unwrap(NativeQuery.class).setResultTransformer(Transformers.ALIAS_TO_ENTITY_MAP);
            query.setParameter("ids", ids);
            query.setParameter("company_id", cid);
            List result = query.getResultList();
            results = MapperUtils.underscoreToCamelcase(result);
        }
        return results;
    }

    public E delete(Long cid, String uid, @NotNull ID id) throws Exception{
        valid(cid, uid, Constants.CMD_STATUS);

        E entity = getById(cid, id);
        entity.setStatus(Constants.ENTITY_INACTIVE);
        entity.setUpdateBy(uid);
        entity.setCompanyId(cid);

        beforeDelete(cid, uid, entity);

        entity = (E) repository.save(entity);

        releaseCache(cid, id);

        afterDelete(cid, uid, entity);

        return entity;
    }

    public DTO deleteToDTO(Long cid, String uid, @NotNull ID id) throws Exception{
        return toDTO(delete(cid, uid, id));
    }
    protected void afterDelete(Long cid, String uid, E entity) {
    }

    protected void beforeDelete(Long cid, String uid, E entity) {

    }


    @Transactional
    public E update(Long cid, String uid, @NotNull ID id, DTO dto) throws Exception {
        valid(cid, uid, dto, Constants.CMD_UPDATE);

        E entity = getById(cid, id);
        E update = JsonObject.mapFrom(dto).mapTo(entityClass);

        if (update.getStatus() == null) {
            update.setStatus(entity.getStatus());
        }
        BeanUtils.copyProperties(update, entity, "companyId", "createBy", "createDate", "modifiedDate", "version", "id");
        entity.setUpdateBy(uid);
        entity.markNotNew();

        beforeUpdate(cid, uid, update);
        entity = (E) repository.save(entity);

        updateCache(cid, id, toDTO(entity));

        afterUpdate(cid, uid, update);

        return entity;
    }

    @Transactional
    public DTO updateToDTO(Long cid, String uid, @NotNull ID id, DTO dto) throws Exception {
        return toDTO(update(cid, uid, id, dto));
    }
    protected void afterUpdate(Long cid, String uid, E update) {
    }

    protected void beforeUpdate(Long cid, String uid, E update) {

    }

    public Page search(Long cid, @PageableDefault() Pageable pageable) {
        Page<E> page = repository.search(cid, pageable);
        List<DTO> newList = toDTOs(page.getContent());
        return new PageImpl<>(newList, pageable, page.getTotalElements());
    }

    public Page<E> filter(Map<String, Object> filter, @PageableDefault() Pageable pageable) {

        if (filter == null || filter.isEmpty()) {
            return repository.findAll(pageable);
        } else {
            StringBuffer sql = new StringBuffer("select ");
            filter.forEach((key, value) -> {
                sql.append(" item").append(key).append(",");
            });
            em.createQuery(sql.toString());
        }
        return null;
    }

    public List<E> list(Long cid) {
        return repository.listAll(cid, Constants.ENTITY_ACTIVE);
    }

    @SneakyThrows
    public DTO toDTO(E model){

        return MapperUtils.map(model, dtoClass);
    }
    public E buildModel(DTO dto){
        return JsonObject.mapFrom(dto).mapTo(entityClass);
    }

    public List<DTO> toDTOs(List<E> models){
        return models.stream().map(this::toDTO).collect(Collectors.toList());
    }
    public List<E> buildModels(List<DTO> dtos){
        return dtos.stream().map(this::buildModel).collect(Collectors.toList());
    }
}