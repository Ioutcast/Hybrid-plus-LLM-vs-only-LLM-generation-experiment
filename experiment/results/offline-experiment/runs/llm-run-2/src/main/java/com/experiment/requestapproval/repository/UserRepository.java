package com.experiment.requestapproval.repository;

import com.experiment.requestapproval.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, String> {
}
