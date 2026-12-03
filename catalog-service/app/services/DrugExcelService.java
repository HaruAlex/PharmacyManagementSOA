package services;

import models.Drug;
import models.DrugGroup;
import models.Manufacturer;
import models.Unit;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import repositories.DrugGroupRepository;
import repositories.DrugRepository;
import repositories.ManufacturerRepository;
import repositories.UnitRepository;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Kiểm tra tệp Excel thuốc và xuất danh mục thuốc đang kinh doanh thành XLSX. */
@Singleton
public class DrugExcelService {
    private static final String[] HEADERS = {
            "code", "name", "activeIngredient", "concentration", "dosageForm", "storageCondition",
            "barcode", "groupId", "manufacturerId", "primaryUnitId", "drugType",
            "registrationNumber", "description"
    };

    private final DrugRepository drugs;
    private final DrugGroupRepository groups;
    private final ManufacturerRepository manufacturers;
    private final UnitRepository units;

    @Inject
    public DrugExcelService(
            DrugRepository drugs,
            DrugGroupRepository groups,
            ManufacturerRepository manufacturers,
            UnitRepository units) {
        this.drugs = drugs;
        this.groups = groups;
        this.manufacturers = manufacturers;
        this.units = units;
    }

    /**
     * Nhập các dòng hợp lệ trong cùng một giao dịch.
     * Nếu có lỗi, trả về số dòng và không ghi bất kỳ thuốc nào vào cơ sở dữ liệu.
     */
    public ImportResult importWorkbook(InputStream input) throws IOException {
        Workbook parsed;
        try {
            parsed = WorkbookFactory.create(input);
        } catch (IOException | org.apache.poi.EncryptedDocumentException exception) {
            throw new IllegalArgumentException("The uploaded file is not a valid Excel workbook", exception);
        }
        try (Workbook workbook = parsed) {
            if (workbook.getNumberOfSheets() == 0) {
                throw new IllegalArgumentException("The workbook must contain a worksheet");
            }
            Sheet sheet = workbook.getSheetAt(0);
            Row header = sheet.getRow(0);
            if (header == null) {
                throw new IllegalArgumentException("The first worksheet row must contain column headers");
            }

            DataFormatter formatter = new DataFormatter(Locale.ROOT);
            Map<String, Integer> columns = readHeaders(header, formatter);
            List<ImportError> errors = new ArrayList<>();
            List<Drug> parsedDrugs = new ArrayList<>();
            Set<String> codes = new HashSet<>();
            Set<String> barcodes = new HashSet<>();

            for (int rowIndex = 1; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
                Row row = sheet.getRow(rowIndex);
                if (isEmpty(row, formatter)) continue;
                try {
                    Drug drug = parseDrug(row, rowIndex + 1, columns, formatter);
                    validateDrug(drug, rowIndex + 1, errors);
                    String normalizedCode = drug.getCode().toUpperCase(Locale.ROOT);
                    if (!codes.add(normalizedCode) || drugs.findByCode(drug.getCode()).isPresent()) {
                        addError(errors, rowIndex + 1, "code", "Drug code already exists");
                    }
                    if (drug.getBarcode() != null) {
                        String normalizedBarcode = drug.getBarcode().toUpperCase(Locale.ROOT);
                        if (!barcodes.add(normalizedBarcode)
                                || drugs.findByBarcodeIncludingInactive(drug.getBarcode()).isPresent()) {
                            addError(errors, rowIndex + 1, "barcode", "Drug barcode already exists");
                        }
                    }
                    parsedDrugs.add(drug);
                } catch (IllegalArgumentException exception) {
                    addError(errors, rowIndex + 1, "row", exception.getMessage());
                }
            }

            if (parsedDrugs.isEmpty() && errors.isEmpty()) {
                addError(errors, 0, "rows", "The worksheet contains no drug rows");
            }
            if (!errors.isEmpty()) {
                return new ImportResult(0, errors);
            }
            List<Drug> created = drugs.createBatch(parsedDrugs);
            return new ImportResult(created.size(), List.of());
        }
    }

    public byte[] exportWorkbook(List<Drug> drugsToExport) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Drugs");
            Row header = sheet.createRow(0);
            for (int column = 0; column < HEADERS.length; column++) {
                header.createCell(column).setCellValue(HEADERS[column]);
            }

            int rowIndex = 1;
            for (Drug drug : drugsToExport) {
                Row row = sheet.createRow(rowIndex++);
                setCell(row, 0, drug.getCode());
                setCell(row, 1, drug.getName());
                setCell(row, 2, drug.getActiveIngredient());
                setCell(row, 3, drug.getConcentration());
                setCell(row, 4, drug.getDosageForm());
                setCell(row, 5, drug.getStorageCondition());
                setCell(row, 6, drug.getBarcode());
                setCell(row, 7, drug.getGroupId());
                setCell(row, 8, drug.getManufacturerId());
                setCell(row, 9, drug.getPrimaryUnitId());
                setCell(row, 10, drug.getDrugType());
                setCell(row, 11, drug.getRegistrationNumber());
                setCell(row, 12, drug.getDescription());
            }
            for (int column = 0; column < HEADERS.length; column++) {
                sheet.setColumnWidth(column, Math.min(60 * 256, Math.max(16 * 256, HEADERS[column].length() * 400)));
            }
            workbook.write(output);
            return output.toByteArray();
        }
    }

    public List<Drug> findDrugsForExport(String query, Long groupId, String type) {
        return drugs.findAllForExport(query, groupId, type);
    }

    private Map<String, Integer> readHeaders(Row header, DataFormatter formatter) {
        Map<String, Integer> columns = new HashMap<>();
        for (int column = 0; column < header.getLastCellNum(); column++) {
            String value = formatter.formatCellValue(header.getCell(column)).trim();
            if (!value.isEmpty()) {
                String key = value.toLowerCase(Locale.ROOT);
                if (columns.put(key, column) != null) {
                    throw new IllegalArgumentException("Duplicate workbook column: " + value);
                }
            }
        }
        for (String required : new String[] {"code", "name", "groupId", "manufacturerId", "primaryUnitId"}) {
            if (!columns.containsKey(required.toLowerCase(Locale.ROOT))) {
                throw new IllegalArgumentException("Missing required workbook column: " + required);
            }
        }
        return columns;
    }

    private Drug parseDrug(Row row, int rowNumber, Map<String, Integer> columns, DataFormatter formatter) {
        Drug drug = new Drug();
        drug.setCode(required(row, columns, formatter, "code"));
        drug.setName(required(row, columns, formatter, "name"));
        drug.setGroupId(requiredId(row, columns, formatter, "groupId"));
        drug.setManufacturerId(requiredId(row, columns, formatter, "manufacturerId"));
        drug.setPrimaryUnitId(requiredId(row, columns, formatter, "primaryUnitId"));
        drug.setActiveIngredient(optional(row, columns, formatter, "activeIngredient"));
        drug.setConcentration(optional(row, columns, formatter, "concentration"));
        drug.setDosageForm(optional(row, columns, formatter, "dosageForm"));
        drug.setStorageCondition(optional(row, columns, formatter, "storageCondition"));
        drug.setBarcode(optional(row, columns, formatter, "barcode"));
        drug.setRegistrationNumber(optional(row, columns, formatter, "registrationNumber"));
        drug.setDescription(optional(row, columns, formatter, "description"));
        String drugType = optional(row, columns, formatter, "drugType");
        if (drugType == null) drugType = "OTC";
        drugType = drugType.toUpperCase(Locale.ROOT);
        if (!"OTC".equals(drugType) && !"RX".equals(drugType) && !"CONTROLLED".equals(drugType)) {
            throw new IllegalArgumentException("drugType must be OTC, RX, or CONTROLLED");
        }
        // Đồng bộ các cờ phân loại cũ với drugType để luồng bán hàng và kê đơn sử dụng nhất quán.
        drug.setDrugType(drugType);
        drug.setPrescriptionRequired("RX".equals(drugType) || "CONTROLLED".equals(drugType));
        drug.setControlledDrug("CONTROLLED".equals(drugType));
        return drug;
    }

    private void validateDrug(Drug drug, int rowNumber, List<ImportError> errors) {
        Optional<DrugGroup> group = groups.findById(drug.getGroupId());
        if (!group.isPresent() || !"ACTIVE".equals(group.get().getStatus())) {
            addError(errors, rowNumber, "groupId", "groupId must reference an active drug group");
        }
        Optional<Manufacturer> manufacturer = manufacturers.findById(drug.getManufacturerId());
        if (!manufacturer.isPresent() || !"ACTIVE".equals(manufacturer.get().getStatus())) {
            addError(errors, rowNumber, "manufacturerId", "manufacturerId must reference an active manufacturer");
        }
        Optional<Unit> unit = units.findById(drug.getPrimaryUnitId());
        if (!unit.isPresent() || !"ACTIVE".equals(unit.get().getStatus())) {
            addError(errors, rowNumber, "primaryUnitId", "primaryUnitId must reference an active unit");
        }
    }

    private String required(Row row, Map<String, Integer> columns, DataFormatter formatter, String field) {
        String value = optional(row, columns, formatter, field);
        if (value == null) throw new IllegalArgumentException(field + " is required");
        return value;
    }

    private String optional(Row row, Map<String, Integer> columns, DataFormatter formatter, String field) {
        Integer column = columns.get(field.toLowerCase(Locale.ROOT));
        if (column == null) return null;
        String value = formatter.formatCellValue(row.getCell(column)).trim();
        return value.isEmpty() ? null : value;
    }

    private long requiredId(Row row, Map<String, Integer> columns, DataFormatter formatter, String field) {
        String value = required(row, columns, formatter, field);
        try {
            long id = new BigDecimal(value).longValueExact();
            if (id < 1 || id > Integer.MAX_VALUE) throw new ArithmeticException();
            return id;
        } catch (NumberFormatException | ArithmeticException exception) {
            throw new IllegalArgumentException(field + " must be a positive whole number");
        }
    }

    private boolean isEmpty(Row row, DataFormatter formatter) {
        if (row == null) return true;
        for (int column = row.getFirstCellNum(); column >= 0 && column < row.getLastCellNum(); column++) {
            if (!formatter.formatCellValue(row.getCell(column)).trim().isEmpty()) return false;
        }
        return true;
    }

    private void setCell(Row row, int column, String value) {
        if (value != null) row.createCell(column).setCellValue(value);
    }

    private void setCell(Row row, int column, Long value) {
        if (value != null) row.createCell(column).setCellValue(value.doubleValue());
    }

    private void addError(List<ImportError> errors, int row, String field, String message) {
        errors.add(new ImportError(row, field, message));
    }

    public static final class ImportResult {
        private final int importedCount;
        private final List<ImportError> errors;

        private ImportResult(int importedCount, List<ImportError> errors) {
            this.importedCount = importedCount;
            this.errors = errors;
        }

        public int getImportedCount() { return importedCount; }
        public List<ImportError> getErrors() { return errors; }
        public boolean isSuccessful() { return errors.isEmpty(); }
    }

    public static final class ImportError {
        private final int row;
        private final String field;
        private final String message;

        private ImportError(int row, String field, String message) {
            this.row = row;
            this.field = field;
            this.message = message;
        }

        public int getRow() { return row; }
        public String getField() { return field; }
        public String getMessage() { return message; }
    }
}
