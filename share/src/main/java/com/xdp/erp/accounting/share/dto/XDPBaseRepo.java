package com.xdp.erp.accounting.share.dto;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.NoRepositoryBean;
import org.springframework.data.repository.query.Param;
import com.xdp.lib.models.BaseEntity;
import java.io.Serializable;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@NoRepositoryBean
public interface XDPBaseRepo<E extends BaseEntity, ID extends Serializable> extends JpaRepository<E, ID> {

    @Query("SELECT e FROM #{#entityName} e WHERE e.companyId = :companyId and (e.status = :status or (coalesce(:status, -1) = -1) ) ")
    List<E> listAll(@Param("companyId") Long var1, @Param("status") Integer var2);

    @Query("SELECT e FROM #{#entityName} e WHERE e.companyId = :companyId and e.status = :status ")
    Page<E> getAllByCompanyAndStatus(@Param("companyId") Long companyId, @Param("status") Integer status, Pageable pageable);

    @Query("SELECT e FROM #{#entityName} e WHERE e.companyId = :companyId ")
    Page<E> search(@Param("companyId") Long companyId, Pageable pageable);

    @Query("SELECT e FROM #{#entityName} e WHERE e.companyId = :companyId and e.id = :id")
    Optional<E> getIdByCompany(@Param("companyId") Long companyId, @Param("id") ID id);

    List<E> findByIdIn(Set<ID> ids);

}