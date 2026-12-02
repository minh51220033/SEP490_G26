package com.cvdcms.repository;

import com.cvdcms.entity.StaffProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface DispatchDoctorRepository extends JpaRepository<StaffProfile, Long> {
    @Query("select distinct s from StaffProfile s left join fetch s.user u where s.status = com.cvdcms.entity.enums.StaffStatus.ACTIVE and u.primaryRole = com.cvdcms.entity.enums.PrimaryRole.DOCTOR order by s.fullName")
    List<StaffProfile> findAllActiveDoctors();

    default List<StaffProfile> eligible(Long branch, LocalDate day) {
        return findAllActiveDoctors().stream()
                .filter(s -> branch == null || s.getActiveBranchIds(day).contains(branch))
                .toList();
    }
}