package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import models.Prescription;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import play.libs.Json;
import services.PrescriptionService;
import security.BranchContext;
import security.BranchContext.BranchContextException;
import security.SalesBranchSupport;

import javax.inject.Inject;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;

import static play.mvc.Results.*;

/**
 * SalesPrescriptionController - REST API cho quản lý đơn thuốc
 * 
 * Base Path: /api/v1/sales/prescriptions
 * 
 * Features:
 * - Lập đơn thuốc
 * - Tìm kiếm đơn thuốc
 * - Gắn đơn thuốc với chi nhánh đã xác thực
 * - Tồn kho FEFO chỉ được trừ một lần khi hoàn tất hóa đơn
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
public class SalesPrescriptionController extends Controller {
    
    private final PrescriptionService prescriptionService;
    
    @Inject
    public SalesPrescriptionController(PrescriptionService prescriptionService) {
        this.prescriptionService = prescriptionService;
    }
    
    /**
     * POST /api/v1/sales/prescriptions/create
     * 
     * Lập đơn thuốc mới
     * 
     * Request Body:
     * {
     *   "prescriptionCode": "ĐT-001",
     *   "customerId": 100,
     *   "prescriberName": "Dr. Trần",
     *   "facilityName": "Bệnh viện A",
     *   "prescriptionDate": "2026-11-26",
     *   "notes": "Đơn thuốc cảm cúm",
     *   "createdBy": 1
     * }
     */
    public Result createPrescription(Http.Request request) {
        try {
            BranchContext context = SalesBranchSupport.context(request);
            context.requireRole("SP", "AD");
            long branchId = SalesBranchSupport.requireWriteBranch(request);
            JsonNode json = request.body().asJson();
            
            if (json == null) {
                return badRequest("{\"error\": \"Invalid JSON\"}").as("application/json");
            }

            SalesBranchSupport.verifyBodyBranch(json, branchId);
            
            // Parse request
            String prescriptionCode = json.has("prescriptionCode") ? json.get("prescriptionCode").asText() : null;
            Long customerId = json.has("customerId") ? json.get("customerId").asLong() : null;
            String prescriberName = json.has("prescriberName") ? json.get("prescriberName").asText() : null;
            String facilityName = json.has("facilityName") ? json.get("facilityName").asText() : null;
            String prescriptionDateStr = json.has("prescriptionDate") ? json.get("prescriptionDate").asText() : null;
            String notes = json.has("notes") ? json.get("notes").asText() : null;
            long createdBy = context.userId();
            SalesBranchSupport.verifyBodyActor(json, "createdBy", createdBy);
            
            // Create Prescription
            Prescription prescription = new Prescription();
            prescription.setPrescriptionCode(prescriptionCode);
            if (customerId != null && customerId > 0) {
                prescription.setCustomerId(customerId);
            }
            prescription.setPrescriberName(prescriberName);
            prescription.setFacilityName(facilityName);
            if (prescriptionDateStr != null) {
                prescription.setPrescriptionDate(LocalDate.parse(prescriptionDateStr));
            }
            prescription.setNotes(notes);
            prescription.setCreatedBy(createdBy);
            prescription.setBranchId(branchId);
            
            // Create via service
            Prescription created = prescriptionService.createPrescription(prescription);
            
            return created(toJson(created)).as("application/json");
            
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (DateTimeParseException e) {
            return badRequest("{\"error\": \"Invalid prescriptionDate; use YYYY-MM-DD\"}").as("application/json");
        } catch (IllegalArgumentException e) {
            return badRequest("{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        } catch (Exception e) {
            return internalServerError("{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        }
    }

    public Result listPrescriptions(Http.Request request) {
        try {
            SalesBranchSupport.context(request).requireRole("SP", "AD");
            List<Prescription> prescriptions = prescriptionService.getPrescriptions(
                    SalesBranchSupport.readScope(request));
            return ok(toJsonArray(prescriptions)).as("application/json");
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (Exception e) {
            return internalServerError("{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        }
    }
    
    /**
     * GET /api/v1/sales/prescriptions/:id
     * 
     * Lấy đơn thuốc theo ID
     */
    public Result getPrescription(Http.Request request, Long id) {
        try {
            SalesBranchSupport.context(request).requireRole("SP", "AD");
            Long branchScope = SalesBranchSupport.readScope(request);
            Optional<Prescription> prescription = prescriptionService.getPrescriptionById(id, branchScope);
            
            if (!prescription.isPresent()) {
                return notFound("{\"error\": \"Prescription not found\"}").as("application/json");
            }

            return ok(toJson(prescription.get())).as("application/json");
            
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (Exception e) {
            return internalServerError("{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        }
    }

    public Result updatePrescription(Http.Request request, Long id) {
        try {
            SalesBranchSupport.context(request).requireRole("SP", "AD");
            long branchId = SalesBranchSupport.requireWriteBranch(request);
            JsonNode json = request.body().asJson();
            if (json == null) return badRequest("{\"error\": \"Invalid JSON\"}").as("application/json");
            SalesBranchSupport.verifyBodyBranch(json, branchId);
            Prescription prescription = parsePrescription(json);
            prescription.setPrescriptionId(id);
            Prescription updated = prescriptionService.updatePrescription(
                    prescription, branchId);
            return ok(toJson(updated)).as("application/json");
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (IllegalArgumentException e) {
            return badRequest("{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        } catch (IllegalStateException e) {
            return status(CONFLICT, "{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        } catch (Exception e) {
            return internalServerError("{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        }
    }

    public Result approvePrescription(Http.Request request, Long id) {
        return transitionPrescription(request, id, Prescription.PrescriptionStatus.APPROVED);
    }

    public Result dispensePrescription(Http.Request request, Long id) {
        return transitionPrescription(request, id, Prescription.PrescriptionStatus.DISPENSED);
    }

    public Result cancelPrescription(Http.Request request, Long id) {
        return transitionPrescription(request, id, Prescription.PrescriptionStatus.CANCELLED);
    }

    private Result transitionPrescription(Http.Request request, Long id,
                                          Prescription.PrescriptionStatus status) {
        try {
            SalesBranchSupport.context(request).requireRole("SP", "AD");
            long branchId = SalesBranchSupport.requireWriteBranch(request);
            Prescription updated = prescriptionService.transitionStatus(id, status, branchId);
            return ok(toJson(updated)).as("application/json");
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (IllegalArgumentException e) {
            return badRequest("{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        } catch (IllegalStateException e) {
            return status(CONFLICT, "{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        } catch (Exception e) {
            return internalServerError("{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        }
    }
    
    /**
     * GET /api/v1/sales/prescriptions/by-code/:code
     * 
     * Lấy đơn thuốc theo mã
     */
    public Result getPrescriptionByCode(Http.Request request, String code) {
        try {
            SalesBranchSupport.context(request).requireRole("SP", "AD");
            Long branchScope = SalesBranchSupport.readScope(request);
            Optional<Prescription> prescription = prescriptionService.getPrescriptionByCode(code, branchScope);
            
            if (!prescription.isPresent()) {
                return notFound("{\"error\": \"Prescription not found\"}").as("application/json");
            }
            
            return ok(toJson(prescription.get())).as("application/json");
            
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (Exception e) {
            return internalServerError("{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        }
    }
    
    /**
     * GET /api/v1/sales/prescriptions/by-customer/:customerId
     * 
     * Lấy tất cả đơn thuốc của một khách hàng
     */
    public Result getPrescriptionsByCustomerId(Http.Request request, Long customerId) {
        try {
            SalesBranchSupport.context(request).requireRole("SP", "AD");
            Long branchScope = SalesBranchSupport.readScope(request);
            List<Prescription> prescriptions =
                    prescriptionService.getPrescriptionsByCustomerId(customerId, branchScope);
            
            return ok(toJsonArray(prescriptions)).as("application/json");
            
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (Exception e) {
            return internalServerError("{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        }
    }
    
    /**
     * GET /api/v1/sales/prescriptions/by-date/:date
     * 
     * Lấy đơn thuốc theo ngày
     */
    public Result getPrescriptionsByDate(Http.Request request, String date) {
        try {
            SalesBranchSupport.context(request).requireRole("SP", "AD");
            Long branchScope = SalesBranchSupport.readScope(request);
            LocalDate prescriptionDate = LocalDate.parse(date);
            List<Prescription> prescriptions =
                    prescriptionService.getPrescriptionsByDate(prescriptionDate, branchScope);
            
            return ok(toJsonArray(prescriptions)).as("application/json");
            
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (DateTimeParseException e) {
            return badRequest("{\"error\": \"Invalid date; use YYYY-MM-DD\"}").as("application/json");
        } catch (Exception e) {
            return internalServerError("{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        }
    }
    
    /**
     * DELETE /api/v1/sales/prescriptions/:id
     * 
     * Xóa đơn thuốc
     */
    public Result deletePrescription(Http.Request request, Long id) {
        try {
            SalesBranchSupport.context(request).requireRole("SP", "AD");
            Long branchScope = SalesBranchSupport.readScope(request);
            boolean deleted = prescriptionService.deletePrescription(id, branchScope);
            
            if (!deleted) {
                return notFound("{\"error\": \"Prescription not found\"}").as("application/json");
            }
            
            return noContent();
            
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (IllegalArgumentException e) {
            return badRequest("{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        } catch (Exception e) {
            return internalServerError("{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        }
    }
    
    /**
     * GET /api/v1/sales/prescriptions/count/:customerId
     * 
     * Lấy số lượng đơn thuốc của khách hàng
     */
    public Result getPrescriptionCount(Http.Request request, Long customerId) {
        try {
            SalesBranchSupport.context(request).requireRole("SP", "AD");
            Long branchScope = SalesBranchSupport.readScope(request);
            int count = prescriptionService.getPrescriptionCountByCustomerId(customerId, branchScope);
            
            String json = "{\"customerId\": " + customerId + ", \"count\": " + count + "}";
            return ok(json).as("application/json");
            
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (IllegalArgumentException e) {
            return badRequest("{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        } catch (Exception e) {
            return internalServerError("{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        }
    }
    
    // ========== Helper Methods ==========
    
    /**
     * Convert Prescription to JSON string
     */
    private String toJson(Prescription prescription) {
        ObjectNode json = Json.newObject();
        json.put("prescriptionId", prescription.getPrescriptionId());
        json.put("prescriptionCode", prescription.getPrescriptionCode());
        if (prescription.getBranchId() == null) {
            json.putNull("branchId");
        } else {
            json.put("branchId", prescription.getBranchId());
        }
        if (prescription.getCustomerId() == null) {
            json.putNull("customerId");
        } else {
            json.put("customerId", prescription.getCustomerId());
        }
        json.put("prescriberName", prescription.getPrescriberName());
        if (prescription.getFacilityName() == null) {
            json.putNull("facilityName");
        } else {
            json.put("facilityName", prescription.getFacilityName());
        }
        json.put("prescriptionDate", prescription.getPrescriptionDate().toString());
        if (prescription.getNotes() == null) {
            json.putNull("notes");
        } else {
            json.put("notes", prescription.getNotes());
        }
        json.put("createdBy", prescription.getCreatedBy());
        json.put("createdAt", prescription.getCreatedAt().toString());
        json.put("status", prescription.getStatus().name());
        return Json.stringify(json);
    }

    private Prescription parsePrescription(JsonNode json) {
        Prescription prescription = new Prescription();
        if (json.has("customerId") && !json.get("customerId").isNull()) {
            prescription.setCustomerId(json.get("customerId").asLong());
        }
        prescription.setPrescriberName(json.has("prescriberName")
                ? json.get("prescriberName").asText() : null);
        prescription.setFacilityName(json.has("facilityName")
                ? json.get("facilityName").asText() : null);
        if (json.has("prescriptionDate") && !json.get("prescriptionDate").isNull()) {
            prescription.setPrescriptionDate(LocalDate.parse(json.get("prescriptionDate").asText()));
        }
        prescription.setNotes(json.has("notes") ? json.get("notes").asText() : null);
        return prescription;
    }
    
    /**
     * Convert List<Prescription> to JSON string
     */
    private String toJsonArray(List<Prescription> prescriptions) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < prescriptions.size(); i++) {
            sb.append(toJson(prescriptions.get(i)));
            if (i < prescriptions.size() - 1) {
                sb.append(",");
            }
        }
        sb.append("]");
        return sb.toString();
    }
}
