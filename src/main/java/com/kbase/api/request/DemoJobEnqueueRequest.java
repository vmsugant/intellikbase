package com.kbase.api.request;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class DemoJobEnqueueRequest {

    @Size(max = 500)
    private String note;
}
