package com.cvdcms.repository;

import com.cvdcms.entity.PatientProfile;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReceptionPatientRepository extends JpaRepository<PatientProfile, Long> {}
