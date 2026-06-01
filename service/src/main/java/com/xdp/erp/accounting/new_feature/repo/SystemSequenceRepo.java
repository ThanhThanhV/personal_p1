package com.xdp.erp.accounting.new_feature.repo;

import com.xdp.erp.accounting.new_feature.model.SystemSequence;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

@Repository
public interface SystemSequenceRepo extends JpaRepository<SystemSequence, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select s
            from SystemSequence s
            where s.cid = :cid
            and s.code = :code
            """)
    Optional<SystemSequence> findByCidAndCodeForUpdate(@Param("cid") Long cid, @Param("code") String code);

}