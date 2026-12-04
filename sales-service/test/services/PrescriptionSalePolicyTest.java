package services;

import models.Prescription;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PrescriptionSalePolicyTest {
    // BE-76: duoc phan ban thuoc theo don, nhung thuoc PrescriptionRequired can du lieu don.
    @Test
    void prescriptionRequiredDrugCannotBeSoldWithoutPrescription() {
        assertThrows(IllegalArgumentException.class,
                () -> PrescriptionSalePolicy.validate(null, true, false));
    }

    // BE-77: thuoc kiem soat can benh nhan, bac si va ngay ke don.
    @Test
    void controlledDrugRequiresPatientPrescriberAndPrescriptionDate() {
        Prescription incomplete = new Prescription();
        incomplete.setPrescriberName("Dr. Example");
        incomplete.setFacilityName("Clinic");
        incomplete.setCustomerId(10L);
        incomplete.setPrescriptionDate(LocalDate.of(2026, 5, 1));

        assertThrows(IllegalArgumentException.class,
                () -> PrescriptionSalePolicy.validate(incomplete, false, true, 11L));
    }

    @Test
    void completeControlledPrescriptionAndOverTheCounterSaleAreAllowed() {
        Prescription complete = new Prescription();
        complete.setCustomerId(10L);
        complete.setPrescriberName("Dr. Example");
        complete.setFacilityName("Clinic");
        complete.setPrescriptionDate(LocalDate.of(2026, 5, 1));

        assertDoesNotThrow(() -> PrescriptionSalePolicy.validate(complete, true, true, 10L));
        assertDoesNotThrow(() -> PrescriptionSalePolicy.validate(null, false, false));
    }
}
