package com.restogest.backend.sync.client;

import static com.restogest.backend.sync.dto.SyncDtos.*;

public interface SyncClient {
    SyncBatchResponse send(SyncBatchRequest request);
}
