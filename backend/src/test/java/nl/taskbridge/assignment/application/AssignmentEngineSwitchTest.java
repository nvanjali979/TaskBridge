package nl.taskbridge.assignment.application;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.UUID;

import nl.taskbridge.assignment.domain.OfferReleased;
import nl.taskbridge.assignment.infrastructure.AssignmentOfferRepository;
import nl.taskbridge.assignment.infrastructure.CandidateFinder;
import nl.taskbridge.booking.application.BookingAssignmentFacade;
import nl.taskbridge.booking.domain.BookingRequested;
import nl.taskbridge.catalogue.application.CatalogueService;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;

/** While automatic matching is switched off, bookings are left alone and no offers are made. */
class AssignmentEngineSwitchTest {

    private final BookingAssignmentFacade bookings = mock(BookingAssignmentFacade.class);
    private final CandidateFinder candidates = mock(CandidateFinder.class);
    private final OfferWriter offers = mock(OfferWriter.class);
    private final AssignmentOfferRepository offerRepository = mock(AssignmentOfferRepository.class);

    private final AssignmentEngine engine = new AssignmentEngine(bookings, mock(CatalogueService.class), candidates,
            offers, offerRepository, new AssignmentProperties(false, null, null, null, null, null),
            mock(PlatformTransactionManager.class));

    @Test
    void newBookingsAreNotMatched() {
        engine.on(new BookingRequested(UUID.randomUUID()));
        verifyNoInteractions(bookings, candidates, offers, offerRepository);
    }

    @Test
    void releasedOffersAreNotReMatched() {
        engine.on(new OfferReleased(UUID.randomUUID()));
        verifyNoInteractions(bookings, candidates, offers, offerRepository);
    }
}
