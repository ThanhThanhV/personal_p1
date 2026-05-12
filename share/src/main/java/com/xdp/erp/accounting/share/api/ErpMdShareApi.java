package com.xdp.erp.accounting.share.api;

import com.google.common.collect.Sets;
import com.xdp.cache.service.XdpCache;
import com.xdp.cache.service.XdpCacheManager;
import com.xdp.lib.dto.BaseResponse;
import com.xdp.lib.utils.HttpUtils;
import com.xdp.lib.utils.StaticContextAccessor;
import com.xdp.user.share.UserConstant;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Component
public class ErpMdShareApi {
    @Value("${nspace.service.erp-md.url}")
    public String uri;
    @Value("${nspace.service.erp-md.headers}")
    public String headers;

    public static final String CACHE_OBJECT_IDENTIFY= "ERP_MD_CACHE";
    private XdpCache<String, Map<String, Object>> erpCategoryCache;

    public ErpMdShareApi() {
    }

    public JsonObject createHeader(Long cid, String uid) {
        JsonObject headers = new JsonObject(this.headers);
        headers.put(UserConstant.COMPANY_KEY, cid);
        if (!StringUtils.isEmpty(uid)) {
            headers.put(UserConstant.USER_KEY, uid);
        }
        return headers;
    }

    /**
     * convert id thanh cache key
     * **/
    public String toCacheKey(Long cid, String type, Long id){
        return cid + "#" + type + "#" + id;
    }
    /**
     * convert id thanh cache key
     * **/
    public Set<String> toCacheKey(Long cid, String type, Set<Long> ids){
        return ids.stream().map(m -> {return cid + "#" + type + "#" + m;}).collect(Collectors.toSet());
    }
    /**
     * lay id tu cache key
     * **/
    public Long toId(String cacheKey){
        String[] keyArray = cacheKey.split("#");
        return Long.valueOf(keyArray[keyArray.length - 1]);
    }

    /**
     * Lấy trước danh sách từ cache
     */
    public Map<Long, Map<String, Object>> getCategoryFromCache(Long cid, String type, Set<Long> ids) {
        if (erpCategoryCache == null) {
            XdpCacheManager cacheManager = StaticContextAccessor.getBean(XdpCacheManager.class);

            erpCategoryCache = new XdpCache<>(CACHE_OBJECT_IDENTIFY, 15L);

            cacheManager.putCache(CACHE_OBJECT_IDENTIFY, erpCategoryCache);
        }

        Map<Long, Map<String, Object>> results = new ConcurrentHashMap<>();

        if (ids == null || ids.isEmpty()) {
            return results;
        }

        Set<String> cacheKeys = toCacheKey(cid, type, ids);

        if (cacheKeys == null || cacheKeys.isEmpty()) {
            return results;
        }

        Map<String, Map<String, Object>> dataInCache = erpCategoryCache.get(cacheKeys);

        if (dataInCache == null || dataInCache.isEmpty()) {
            return results;
        }

        dataInCache.forEach((key, value) -> {
            if (value != null) {
                results.put(toId(key), value);
            }
        });

        return results;
    }
    /**
     * lay danh sach danh muc tu API
     * **/
    public List<Map<String, Object>> getCategoryFromApi(Long cid, String uid, String type, Set<Long> ids, String byIdsPath) {
        try {
            HttpHeaders httpHeaders = HttpUtils.of(createHeader(cid, null));
            JsonObject payload = new JsonObject().put("ids", ids);
            HttpEntity httpEntity = HttpUtils.createRequestEntity(HttpMethod.POST, httpHeaders, payload);
            String url = uri + "/" + type + "/" + (StringUtils.isEmpty(byIdsPath) ? "ids" : byIdsPath);
            BaseResponse<List> baseResponse = HttpUtils.internalRequest(url, HttpMethod.POST, httpEntity, List.class);
            if (baseResponse.isSuccess()) {
                return new JsonArray(baseResponse.getData()).getList();
            }
        } catch (Exception ex) {
            log.error("error",ex);
        }
        return null;
    }

    /**
     * lay danh sach danh sach danh muc
     * **/
    public Map<Long, Map<String, Object>> getCategory(Long cid, String uid, String type, Set<Long> ids, String byIdsPath) {
        Map<Long, Map<String, Object>> cacheResults = getCategoryFromCache(cid, type, ids);
        Map<Long, Map<String, Object>> results = new ConcurrentHashMap<>();
        if (!cacheResults.isEmpty()) {
            results.putAll(cacheResults);
        }
        Set<Long> diff = Sets.difference(ids, cacheResults.keySet());
        if (!diff.isEmpty()) {
            List<Map<String, Object>> categories = getCategoryFromApi(cid, uid, type, diff, byIdsPath);
            if (categories != null) {
                for (Map<String, Object> result : categories) {
                    Long id = Long.valueOf(result.get(UserConstant.ID_KEY).toString());
                    erpCategoryCache.put(toCacheKey(cid, type, id), result);
                    results.put(id, result);
                }
            }
        }
        return results;
    }
}