package com.trinhthanh.marketplace.testsupport;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

import java.time.Instant;
import java.util.Collection;
import java.util.UUID;
import org.mockito.invocation.InvocationOnMock;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.events.core.EventPublicationRepository;
import org.springframework.modulith.events.core.PublicationTargetIdentifier;
import org.springframework.modulith.events.core.TargetEventPublication;

/**
 * A test-only seam for a {@code @MockitoSpyBean EventPublicationRepository}: the registration of the completion (a mark
 * or a delete) of a publication whose event mentions the address throws instead of running. The listener's own work has
 * committed by then, so the publication stays incomplete: "the work was done, the bookkeeping failed". Every other
 * call, and every other publication, runs for real. Undo it with {@code Mockito.reset(repository)}.
 */
public final class FailCompletion {

    private FailCompletion() {}

    public static void forEventsMentioning(EventPublicationRepository repository, JdbcTemplate jdbc, String email) {
        org.mockito.stubbing.Answer<Object> answer = call -> {
            if (concerns(call, jdbc, email)) {
                throw new DataAccessResourceFailureException("completion could not be recorded");
            }
            return call.callRealMethod();
        };
        doAnswer(answer)
                .when(repository)
                .markCompleted(any(Object.class), any(PublicationTargetIdentifier.class), any(Instant.class));
        doAnswer(answer).when(repository).markCompleted(any(UUID.class), any(Instant.class));
        doAnswer(answer).when(repository).markCompleted(any(TargetEventPublication.class), any(Instant.class));
        doAnswer(answer).when(repository).deletePublications(any());
    }

    private static boolean concerns(InvocationOnMock call, JdbcTemplate jdbc, String email) {
        for (Object argument : call.getArguments()) {
            if (mentions(argument, jdbc, email)) {
                return true;
            }
        }
        return false;
    }

    private static boolean mentions(Object argument, JdbcTemplate jdbc, String email) {
        if (argument instanceof UUID id) {
            Integer n = jdbc.queryForObject(
                    "select count(*) from event_publication where id = ? and serialized_event like ?",
                    Integer.class,
                    id,
                    "%" + email + "%");
            return n != null && n > 0;
        }
        if (argument instanceof Collection<?> all) {
            return all.stream().anyMatch(each -> mentions(each, jdbc, email));
        }
        if (argument instanceof TargetEventPublication publication) {
            return String.valueOf(publication.getEvent()).contains(email);
        }
        return !(argument instanceof Instant || argument instanceof PublicationTargetIdentifier)
                && String.valueOf(argument).contains(email);
    }
}
