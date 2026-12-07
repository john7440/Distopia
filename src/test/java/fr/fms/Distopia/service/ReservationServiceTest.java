package fr.fms.Distopia.service;

import fr.fms.Distopia.dao.ReservationRepository;
import fr.fms.Distopia.dao.SeanceRepository;
import fr.fms.Distopia.dao.UserRepository;
import fr.fms.Distopia.entities.*;
import fr.fms.Distopia.exceptions.NoSeatsAvailableException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReservationServiceTest {

    @Mock private SeanceRepository seanceRepository;
    @Mock private ReservationRepository reservationRepository;
    @Mock private UserRepository userRepository;

    @InjectMocks
    private ReservationService reservationService;

    //------------test getByUser()----------------
    @Test
    @DisplayName("getByUser() - should calls findByUserIdOrderByReservedAtDesc()")
    void getByUser_ShouldCallFindByUserIdOrderByReservedAtDesc() {
        reservationService.getByUser(1L);

        verify(reservationRepository).findByUserIdOrderByReservedAtDesc(1L);
    }

    //------------test getHistoryByUser()----------------
    @Test
    @DisplayName("getHistoryByUser() - splits upcoming and past reservations, each one sorted")
    void getHistoryByUser_ShouldSplitUpcomingAndPastReservations() {
        Reservation nextWeek = reservationAt(LocalDateTime.now().plusDays(7));
        Reservation tomorrow = reservationAt(LocalDateTime.now().plusDays(1));
        Reservation lastMonth = reservationAt(LocalDateTime.now().minusDays(30));
        Reservation yesterday = reservationAt(LocalDateTime.now().minusDays(1));
        when(reservationRepository.findByUserIdOrderByReservedAtDesc(1L))
                .thenReturn(List.of(nextWeek, lastMonth, tomorrow, yesterday));

        ReservationService.ReservationHistory history = reservationService.getHistoryByUser(1L);

        assertThat(history.upcoming()).containsExactly(tomorrow, nextWeek);
        assertThat(history.past()).containsExactly(yesterday, lastMonth);
        assertThat(history.total()).isEqualTo(4);
    }

    @Test
    @DisplayName("getHistoryByUser() - returns empty lists when the user has no reservation")
    void getHistoryByUser_ShouldReturnEmptyListsWhenNoReservation() {
        when(reservationRepository.findByUserIdOrderByReservedAtDesc(1L)).thenReturn(List.of());

        ReservationService.ReservationHistory history = reservationService.getHistoryByUser(1L);

        assertThat(history.upcoming()).isEmpty();
        assertThat(history.past()).isEmpty();
        assertThat(history.total()).isZero();
    }

    @Test
    @DisplayName("getHistoryByUser() - returns lists that cannot be modified")
    void getHistoryByUser_ShouldReturnUnmodifiableLists() {
        Reservation tomorrow = reservationAt(LocalDateTime.now().plusDays(1));
        when(reservationRepository.findByUserIdOrderByReservedAtDesc(1L)).thenReturn(List.of(tomorrow));

        ReservationService.ReservationHistory history = reservationService.getHistoryByUser(1L);

        assertThatThrownBy(() -> history.upcoming().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> history.past().add(tomorrow)).isInstanceOf(UnsupportedOperationException.class);
    }

    //--------------------helpers avec données réutilisables----------------
    private Reservation reservationAt(LocalDateTime seanceDateTime) {
        Seance seance = new Seance();
        seance.setDateTime(seanceDateTime);
        Reservation reservation = new Reservation();
        reservation.setSeance(seance);
        return reservation;
    }

    private Seance buildSeance(int availableSeats) {
        Movie movie = new Movie();
        movie.setId(10L);
        movie.setDeleted(false);
        Cinema cinema = new Cinema();
        cinema.setId(20L);
        cinema.setDeleted(false);

        Seance seance = new Seance();
        seance.setId(1L);
        seance.setMovie(movie);
        seance.setAvailableSeats(availableSeats);
        seance.setPrice(new BigDecimal("9.50"));
        seance.setDateTime(LocalDateTime.now().plusDays(1));
        seance.setActive(true);
        seance.setCinema(cinema);
        return seance;
    }

    private User buildUser() {
        User user = new User();
        user.setId(2L);
        user.setUsername("alice");
        return user;
    }

    //Pattern de test :
    // GIVEN — on prépare les données fictives
    // WHEN — on appelle la méthode à tester
    // THEN — on vérifie le résultat

    //------Test 1---------Réservation normale avec places dispos-------------
    @Test
    void should_create_reservation_when_seats_are_available() {
        //GIVEN
        Seance seance = buildSeance(10);
        User user = buildUser();

        when(seanceRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(seance));
        when(userRepository.findById(2L)).thenReturn(Optional.of(user));
        when(reservationRepository.findAllByUserIdAndSeanceId(2L, 1L)).thenReturn(List.of());
        when(reservationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        //WHEN
        Reservation result = reservationService.createReservation(1L,2L,3);

        //THEN
        assertThat(result.getQuantity()).isEqualTo(3);
        assertThat(seance.getAvailableSeats()).isEqualTo(7); //10-3
        verify(reservationRepository, times(1)).save(any(Reservation.class));
    }

    //-----Test2--------Plus assez de places---------------------------
    @Test
    void should_throw_exception_when_not_enough_seats_available() {
        //GIVEN
        Seance seance = buildSeance(2);

        when(seanceRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(seance));
        when(userRepository.findById(2L)).thenReturn(Optional.of(buildUser()));

        // WHEN + THEN
        assertThatThrownBy(() -> reservationService.createReservation(1L,2L,5))
        .isInstanceOf(NoSeatsAvailableException.class).hasMessageContaining("2");

        verify(reservationRepository, never()).save(any());
    }

    //-----Test 3---------Séance complète (0 places restantes)
    @Test
    void should_throw_exception_when_seance_is_full(){
        //GIVEN
        Seance seance = buildSeance(0);

        when(seanceRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(seance));
        when(userRepository.findById(2L)).thenReturn(Optional.of(buildUser()));

        //WHEN + THEN
        assertThatThrownBy(() -> reservationService.createReservation(1L,2L,1))
                .isInstanceOf(NoSeatsAvailableException.class);
    }

    //----Test 4-------- fusion si réservation déjà éxistante-----------
    @Test
    void should_update_existing_reservation_instead_of_creating_new(){
        //GIVEN
        Seance seance = buildSeance(10);
        User user = buildUser();

        Reservation existing = new Reservation();
        existing.setId(99L);
        existing.setQuantity(2);
        existing.setUser(user);
        existing.setSeance(seance);

        when(seanceRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(seance));
        when(userRepository.findById(2L)).thenReturn(Optional.of(user));
        when(reservationRepository.findAllByUserIdAndSeanceId(2L, 1L)).thenReturn(List.of(existing));
        when(reservationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        //WHEN
        Reservation result = reservationService.createReservation(1L,2L,3);

        //THEN
        assertThat(result.getQuantity()).isEqualTo(5);
        assertThat(result.getId()).isEqualTo(99L);
        assertThat(seance.getAvailableSeats()).isEqualTo(7);
    }

    //----Test 5 ------------------une réservation avec exactement 1 place restante-------------------
    @Test
    void should_allow_reservation_when_exactly_one_seat_left(){
        //GIVEN
        Seance seance = buildSeance(1);

        when(seanceRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(seance));
        when(userRepository.findById(2L)).thenReturn(Optional.of(buildUser()));
        when(reservationRepository.findAllByUserIdAndSeanceId(2L, 1L)).thenReturn(List.of());
        when(reservationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        //WHEN
        Reservation result = reservationService.createReservation(1L,2L,1);

        //THEN
        assertThat(result.getQuantity()).isEqualTo(1);
        assertThat(seance.getAvailableSeats()).isZero();
    }

    //----------------------test réservation en trop supprimées----------------
    @Test
    @DisplayName("createReservation() - merges and delete duplicate booking")
    void createReservation_ShouldMergeAndDeleteDuplicatedBooking() {
        Seance seance = buildSeance(10);
        User user = buildUser();
        user.setId(1L);

        Reservation r1 = new Reservation();
        r1.setId(100L);
        r1.setQuantity(2);
        r1.setUnitPriceAtBooking(new BigDecimal("9.50"));
        r1.setUser(user);
        r1.setSeance(seance);

        Reservation r2 = new Reservation();
        r2.setId(101L);
        r2.setQuantity(3);
        r2.setUnitPriceAtBooking(new BigDecimal("9.5"));
        r2.setUser(user);
        r2.setSeance(seance);

        List<Reservation> existingList = new ArrayList<>(List.of(r1, r2));

        when(seanceRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(seance));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(reservationRepository.findAllByUserIdAndSeanceId(1L, 1L)).thenReturn(existingList);
        when(reservationRepository.save(any(Reservation.class))).thenAnswer(i -> i.getArgument(0));

        Reservation result = reservationService.createReservation(1L, 1L, 2);

        verify(reservationRepository).deleteAll(existingList.subList(1, existingList.size()));
        verify(reservationRepository).save(r1);

        assertThat(result).isSameAs(r1);
        assertThat(r1.getQuantity()).isEqualTo(7);
        assertThat(seance.getAvailableSeats()).isEqualTo(8);
    }


    @Test
    @DisplayName("createReservation() - throws IllegalArgumentException when quantity is less than one")
    void createReservation_ShouldThrowException_WhenQuantityIsLessThanOne() {
        Seance seance = buildSeance(10);

        when(seanceRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(seance));
        when(userRepository.findById(2L)).thenReturn(Optional.of(buildUser()));

        assertThatThrownBy(() -> reservationService.createReservation(1L, 2L, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("quantité");

        verify(reservationRepository, never()).save(any());
        verify(seanceRepository, never()).save(any());
    }

    @Test
    @DisplayName("createReservation() - throws IllegalStateException when seance is inactive")
    void createReservation_ShouldThrowException_WhenSeanceIsInactive() {
        Seance seance = buildSeance(10);
        seance.setActive(false);

        when(seanceRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(seance));
        when(userRepository.findById(2L)).thenReturn(Optional.of(buildUser()));

        assertThatThrownBy(() -> reservationService.createReservation(1L, 2L, 1))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("séance");

        verify(reservationRepository, never()).save(any());
        verify(seanceRepository, never()).save(any());
    }

    @Test
    @DisplayName("createReservation() - throws IllegalStateException when seance is in the past")
    void createReservation_ShouldThrowException_WhenSeanceIsInThePast() {
        Seance seance = buildSeance(10);
        seance.setDateTime(LocalDateTime.now().minusDays(1));

        when(seanceRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(seance));
        when(userRepository.findById(2L)).thenReturn(Optional.of(buildUser()));

        assertThatThrownBy(() -> reservationService.createReservation(1L, 2L, 1))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("séance");

        verify(reservationRepository, never()).save(any());
        verify(seanceRepository, never()).save(any());
    }

    @Test
    @DisplayName("createReservation() - throws IllegalStateException when movie is deleted")
    void createReservation_ShouldThrowException_WhenMovieIsDeleted() {
        Seance seance = buildSeance(10);
        seance.getMovie().setDeleted(true);

        when(seanceRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(seance));
        when(userRepository.findById(2L)).thenReturn(Optional.of(buildUser()));

        assertThatThrownBy(() -> reservationService.createReservation(1L, 2L, 1))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("film");

        verify(reservationRepository, never()).save(any());
        verify(seanceRepository, never()).save(any());
    }

    //---------------------tests existsByUserAndSeance()--------------------
    @Test
    @DisplayName("existsByUserAndSeance() - return true if the booking exist")
    void existsByUserAndSeance_ShouldReturnTrueIfBookingExist() {
        when(reservationRepository.existsByUserIdAndSeanceId(1L,1L)).thenReturn(true);

        assertThat(reservationService.existsByUserAndSeance(1L,1L)).isTrue();
    }

    @Test
    @DisplayName("existsByUserAndSeance() - return false if the booking not exist")
    void existsByUserAndSeance_ShouldReturnFalseIfBookingNotExist() {
        when(reservationRepository.existsByUserIdAndSeanceId(1L,1L)).thenReturn(false);

        assertThat(reservationService.existsByUserAndSeance(1L,1L)).isFalse();
    }

    //--------------tests findSeance()-------------------------------
    @Test
    @DisplayName("findSeance() - returns the seance when it exists")
    void findSeance_ShouldReturnSeanceWhenItExists() {
        Seance seance = new Seance();
        when(seanceRepository.findById(1L)).thenReturn(Optional.of(seance));

        assertThat(reservationService.findSeance(1L)).containsSame(seance);
    }

    @Test
    @DisplayName("findSeance() - returns empty when the seance does not exist")
    void findSeance_ShouldReturnEmptyWhenSeanceDoesNotExist() {
        when(seanceRepository.findById(1L)).thenReturn(Optional.empty());

        assertThat(reservationService.findSeance(1L)).isEmpty();
    }


    @Test
    @DisplayName("createReservation - captures initial unit price")
    void createReservation_shouldCaptureUnitPrice() {
        Seance seance = buildSeance(10);
        User user = buildUser();

        when(seanceRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(seance));
        when(userRepository.findById(2L)).thenReturn(Optional.of(user));
        when(reservationRepository.findAllByUserIdAndSeanceId(2L, 1L)).thenReturn(List.of());
        when(reservationRepository.save(any(Reservation.class))).thenAnswer(inv -> inv.getArgument(0));

        Reservation result = reservationService.createReservation(1L, 2L, 3);

        assertThat(result.getUnitPriceAtBooking()).isEqualByComparingTo("9.50");
        assertThat(result.getQuantity()).isEqualTo(3);
    }

    @Test
    @DisplayName("createReservation - preserves original unit price")
    void createReservation_shouldPreserveOriginalUnitPrice() {
        Seance seance = buildSeance(10);
        User user = buildUser();

        Reservation existing = new Reservation();
        existing.setId(99L);
        existing.setSeance(seance);
        existing.setUser(user);
        existing.setQuantity(2);
        existing.setUnitPriceAtBooking(new BigDecimal("8.50"));

        when(seanceRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(seance));
        when(userRepository.findById(2L)).thenReturn(Optional.of(user));
        when(reservationRepository.findAllByUserIdAndSeanceId(2L, 1L)).thenReturn(List.of(existing));
        when(reservationRepository.save(any(Reservation.class))).thenAnswer(inv -> inv.getArgument(0));

        Reservation result = reservationService.createReservation(1L, 2L, 3);

        assertThat(result.getQuantity()).isEqualTo(5);
        assertThat(result.getUnitPriceAtBooking()).isEqualByComparingTo("8.50");
    }


    @Test
    @DisplayName("createReservation() - rejects duplicates with different historical prices")
    void createReservation_ShouldRejectDuplicatesWithDifferentPrices() {
        Seance seance = buildSeance(10);
        User user = buildUser();

        Reservation first = new Reservation();
        first.setId(100L);
        first.setUser(user);
        first.setSeance(seance);
        first.setQuantity(2);
        first.setUnitPriceAtBooking(new BigDecimal("8.50"));

        Reservation second = new Reservation();
        second.setId(101L);
        second.setUser(user);
        second.setSeance(seance);
        second.setQuantity(3);
        second.setUnitPriceAtBooking(new BigDecimal("10.50"));

        when(seanceRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(seance));
        when(userRepository.findById(2L)).thenReturn(Optional.of(user));
        when(reservationRepository.findAllByUserIdAndSeanceId(2L, 1L)).thenReturn(List.of(first, second));

        assertThatThrownBy(() -> reservationService.createReservation(1L, 2L, 2)).isInstanceOf(IllegalStateException.class);
        assertThat(first.getQuantity()).isEqualTo(2);
        assertThat(second.getQuantity()).isEqualTo(3);
        assertThat(seance.getAvailableSeats()).isEqualTo(10);

        verify(reservationRepository, never()).deleteAll(anyList());
        verify(reservationRepository, never()).save(any(Reservation.class));
        verify(seanceRepository, never()).save(any(Seance.class));
    }

    @Test
    @DisplayName("createReservation() - rejects a deleted cinema")
    void createReservation_ShouldRejectDeletedCinema() {
        Seance seance = buildSeance(10);
        Cinema cinema = new Cinema();
        cinema.setId(20L);
        cinema.setDeleted(true);

        seance.setCinema(cinema);
        when(seanceRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(seance));
        when(userRepository.findById(2L)).thenReturn(Optional.of(buildUser()));

        assertThatThrownBy(() -> reservationService.createReservation(1L, 2L, 2))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("cinéma");

        assertThat(seance.getAvailableSeats()).isEqualTo(10);
        verifyNoInteractions(reservationRepository);
        verify(seanceRepository, never()).save(any(Seance.class));
    }
}
