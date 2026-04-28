package com.experiment.requestapproval.application;

import com.experiment.requestapproval.domain.Request;
import com.experiment.requestapproval.repository.RequestRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class GetRequestUseCase {

    private final RequestRepository requestRepository;

    public GetRequestUseCase(RequestRepository requestRepository) {
        this.requestRepository = requestRepository;
    }

    @Transactional(readOnly = true)
    public Request execute(UUID id) {
        return requestRepository.findById(id.toString()).orElseThrow(() -> new NotFoundException("Request not found"));
    }
}
