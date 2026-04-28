package com.experiment.requestapproval.application;

import com.experiment.requestapproval.domain.Request;
import com.experiment.requestapproval.repository.RequestRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class CreateRequestUseCase {

    private final RequestRepository requestRepository;

    public CreateRequestUseCase(RequestRepository requestRepository) {
        this.requestRepository = requestRepository;
    }

    @Transactional
    public Request execute(String title, String description, UUID authorId) {
        Request r = new Request(UUID.randomUUID(), title, description, authorId);
        return requestRepository.save(r);
    }
}
