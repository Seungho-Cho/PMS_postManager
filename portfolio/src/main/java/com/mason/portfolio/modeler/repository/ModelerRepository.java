package com.mason.portfolio.modeler.repository;

import java.util.Optional;

import com.mason.portfolio.modeler.entity.Modeler;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ModelerRepository extends JpaRepository<Modeler, Long>, ModelerQueryRepository {

    Optional<Modeler> findByMemberId(Long memberId);

    boolean existsByMemberId(Long memberId);
}
