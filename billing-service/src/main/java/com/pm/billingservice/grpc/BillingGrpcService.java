package com.pm.billingservice.grpc;

import billing.BillingRequest;
import billing.BillingResponse;
import billing.BillingServiceGrpc;
import io.grpc.stub.StreamObserver;
import java.util.UUID;
import net.devh.boot.grpc.server.service.GrpcService;

@GrpcService
public class BillingGrpcService extends BillingServiceGrpc.BillingServiceImplBase {

    @Override
    public void createBillingAccount(
            BillingRequest billingRequest, StreamObserver<BillingResponse> responseObserver) {
        BillingResponse response =
                BillingResponse.newBuilder()
                        .setAccountId(UUID.randomUUID().toString())
                        .setStatus("ACTIVE")
                        .build();
        responseObserver.onNext(response);
        responseObserver.onCompleted();
    }
}
