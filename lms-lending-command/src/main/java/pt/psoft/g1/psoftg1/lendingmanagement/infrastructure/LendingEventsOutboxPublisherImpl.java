package pt.psoft.g1.psoftg1.lendingmanagement.infrastructure;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pt.psoft.g1.psoftg1.lendingmanagement.api.LendingViewAMQP;
import pt.psoft.g1.psoftg1.lendingmanagement.api.LendingViewAMQPMapper;
import pt.psoft.g1.psoftg1.lendingmanagement.model.Lending;
import pt.psoft.g1.psoftg1.lendingmanagement.publishers.LendingEventsPublisher;
import pt.psoft.g1.psoftg1.outbox.Outbox;
import pt.psoft.g1.psoftg1.shared.model.LendingEvents;

@Service
@RequiredArgsConstructor
public class LendingEventsOutboxPublisherImpl implements LendingEventsPublisher {
    private final LendingViewAMQPMapper mapper;
    private final Outbox outbox;

    @Override
    public LendingViewAMQP sendLendingCreated(Lending lending) {
        return send(lending, LendingEvents.LENDING_CREATED);
    }

    @Override
    public LendingViewAMQP sendLendingReturned(Lending lending) {
        return send(lending, LendingEvents.LENDING_RETURNED);
    }

    @Override
    public LendingViewAMQP sendLendingLost(Lending lending) {
        return send(lending, LendingEvents.LENDING_LOST);
    }

    private LendingViewAMQP send(Lending lending, String type) {
        final LendingViewAMQP event = mapper.toLendingViewAMQP(lending);
        outbox.add(type, event);
        return event;
    }
}
