package com.kbase.api;

import com.kbase.api.dto.DemoJobEnqueueResponse;
import com.kbase.api.request.DemoJobEnqueueRequest;
import com.kbase.queue.DemoJobQueueService;
import com.kbase.security.CurrentUserService;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/jobs/demo")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "kbase-queue", name = "enabled", havingValue = "true")
public class DemoJobController {

    private final DemoJobQueueService demoJobQueueService;
    private final CurrentUserService currentUserService;

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    DemoJobEnqueueResponse enqueue(@Valid @RequestBody(required = false) DemoJobEnqueueRequest request) {
        if (request == null) {
            request = new DemoJobEnqueueRequest();
        }
        Long uid = currentUserService.requireUserId();
        UUID jobId = demoJobQueueService.enqueueDemo(uid, request.getNote());
        return new DemoJobEnqueueResponse(jobId, "accepted");
    }
}
