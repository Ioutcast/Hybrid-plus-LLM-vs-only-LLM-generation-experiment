package com.experiment.requestapproval.dto;

import com.experiment.requestapproval.domain.Request;
import com.experiment.requestapproval.domain.RequestStatus;

import java.util.UUID;

public class RequestResponseDto {

    private UUID id;
    private String title;
    private String description;
    private UUID authorId;
    private RequestStatus status;

    public static RequestResponseDto from(Request r) {
        RequestResponseDto d = new RequestResponseDto();
        d.id = r.getId();
        d.title = r.getTitle();
        d.description = r.getDescription();
        d.authorId = r.getAuthorId();
        d.status = r.getStatus();
        return d;
    }

    public UUID getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public UUID getAuthorId() {
        return authorId;
    }

    public RequestStatus getStatus() {
        return status;
    }
}
