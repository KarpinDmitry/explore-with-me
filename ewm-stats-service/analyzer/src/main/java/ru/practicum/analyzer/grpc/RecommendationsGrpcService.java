package ru.practicum.analyzer.grpc;

import io.grpc.stub.StreamObserver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.devh.boot.grpc.server.service.GrpcService;
import ru.practicum.analyzer.service.RecommendationService;
import ru.practicum.ewm.stats.proto.InteractionsCountRequestProto;
import ru.practicum.ewm.stats.proto.RecommendedEventProto;
import ru.practicum.ewm.stats.proto.RecommendationsControllerGrpc;
import ru.practicum.ewm.stats.proto.SimilarEventsRequestProto;
import ru.practicum.ewm.stats.proto.UserPredictionsRequestProto;

import java.util.List;

@Slf4j
@GrpcService
@RequiredArgsConstructor
public class RecommendationsGrpcService extends RecommendationsControllerGrpc.RecommendationsControllerImplBase {

    private final RecommendationService recommendationService;

    @Override
    public void getRecommendationsForUser(UserPredictionsRequestProto request,
                                          StreamObserver<RecommendedEventProto> responseObserver) {
        log.debug("GetRecommendationsForUser: userId={}, max={}", request.getUserId(), request.getMaxResults());
        List<long[]> results = recommendationService
                .getRecommendationsForUser(request.getUserId(), request.getMaxResults());

        for (long[] entry : results) {
            responseObserver.onNext(RecommendedEventProto.newBuilder()
                    .setEventId(entry[0])
                    .setScore((float) Double.longBitsToDouble(entry[1]))
                    .build());
        }
        responseObserver.onCompleted();
    }

    @Override
    public void getSimilarEvents(SimilarEventsRequestProto request,
                                 StreamObserver<RecommendedEventProto> responseObserver) {
        log.debug("GetSimilarEvents: eventId={}, userId={}, max={}",
                request.getEventId(), request.getUserId(), request.getMaxResults());
        List<long[]> results = recommendationService
                .getSimilarEvents(request.getEventId(), request.getUserId(), request.getMaxResults());

        for (long[] entry : results) {
            responseObserver.onNext(RecommendedEventProto.newBuilder()
                    .setEventId(entry[0])
                    .setScore((float) Double.longBitsToDouble(entry[1]))
                    .build());
        }
        responseObserver.onCompleted();
    }

    @Override
    public void getInteractionsCount(InteractionsCountRequestProto request,
                                     StreamObserver<RecommendedEventProto> responseObserver) {
        log.debug("GetInteractionsCount: {} events", request.getEventIdCount());
        List<long[]> results = recommendationService.getInteractionsCount(request.getEventIdList());

        for (long[] entry : results) {
            responseObserver.onNext(RecommendedEventProto.newBuilder()
                    .setEventId(entry[0])
                    .setScore((float) Double.longBitsToDouble(entry[1]))
                    .build());
        }
        responseObserver.onCompleted();
    }
}
