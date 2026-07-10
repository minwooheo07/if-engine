package com.ifengine.repository;

import com.ifengine.domain.IfMaster;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface IfMasterRepository extends JpaRepository<IfMaster, String> {
    List<IfMaster> findByUseYn(String useYn);
}
