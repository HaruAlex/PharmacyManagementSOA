package services;

import models.Prescription;

public final class PrescriptionSalePolicy {
    private PrescriptionSalePolicy() {
    }

    public static void validate(Prescription prescription, boolean prescriptionRequired, boolean controlledDrug) {
        if ((prescriptionRequired || controlledDrug) && prescription == null) {
            throw new IllegalArgumentException("Thuốc này bắt buộc phải liên kết đơn thuốc");
        }
        validate(prescription, prescriptionRequired, controlledDrug,
                prescription == null ? null : prescription.getCustomerId());
    }

    public static void validate(
            Prescription prescription,
            boolean prescriptionRequired,
            boolean controlledDrug,
            Long invoiceCustomerId) {
        if (!(prescriptionRequired || controlledDrug)) {
            return;
        }
        if (prescription == null) {
            throw new IllegalArgumentException("Thuốc này bắt buộc phải liên kết đơn thuốc");
        }
        if (prescription.getCustomerId() == null
                || invoiceCustomerId == null
                || !prescription.getCustomerId().equals(invoiceCustomerId)
                || isBlank(prescription.getPrescriberName())
                || isBlank(prescription.getFacilityName())
                || prescription.getPrescriptionDate() == null) {
            throw new IllegalArgumentException(
                    "Đơn thuốc phải có cùng bệnh nhân với hóa đơn, bác sĩ, cơ sở khám và ngày kê");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
