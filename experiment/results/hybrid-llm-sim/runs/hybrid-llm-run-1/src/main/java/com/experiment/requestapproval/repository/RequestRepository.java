package com.experiment.requestapproval.repository;

import com.experiment.requestapproval.domain.Request;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RequestRepository extends JpaRepository<Request, String> {
}
