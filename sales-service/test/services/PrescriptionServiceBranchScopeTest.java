package services;

import models.Prescription;
import org.junit.jupiter.api.Test;
import repositories.PrescriptionRepository;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PrescriptionServiceBranchScopeTest {

    @Test
    void lookupPassesRequestedBranchScopeToRepository() {
        PrescriptionRepository repository = mock(PrescriptionRepository.class);
        when(repository.findById(12L, 3L)).thenReturn(Optional.empty());

        new PrescriptionService(repository).getPrescriptionById(12L, 3L);

        verify(repository).findById(12L, 3L);
    }

    @Test
    void createRejectsPrescriptionWithoutBranchOwnership() {
        PrescriptionRepository repository = mock(PrescriptionRepository.class);
        Prescription prescription = new Prescription();
        prescription.setPrescriptionCode("RX-BRANCH-TEST");
        prescription.setPrescriberName("Test prescriber");
        prescription.setPrescriptionDate(LocalDate.now());
        prescription.setCreatedBy(1L);

        assertThrows(IllegalArgumentException.class,
                () -> new PrescriptionService(repository).createPrescription(prescription));
    }
}
