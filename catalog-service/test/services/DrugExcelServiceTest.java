package services;

import models.Drug;
import models.DrugGroup;
import models.Manufacturer;
import models.Unit;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.Test;
import repositories.CatalogTestSupport;
import repositories.DrugGroupRepository;
import repositories.DrugRepository;
import repositories.ManufacturerRepository;
import repositories.UnitRepository;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Kiểm thử kiểm tra workbook, nhập nguyên tử và cấu trúc tệp Excel được xuất. */
public class DrugExcelServiceTest extends CatalogTestSupport {
    @Test
    public void importsValidRowsAndPreservesDrugFields() throws Exception {
        long[] references = createReferences("IMP1");
        DrugExcelService service = app.injector().instanceOf(DrugExcelService.class);

        DrugExcelService.ImportResult result = service.importWorkbook(
                new ByteArrayInputStream(workbook(references, "D-IMP1", "Imported medicine", "RX", true)));

        assertTrue(result.isSuccessful());
        assertEquals(1, result.getImportedCount());
        Drug imported = app.injector().instanceOf(DrugRepository.class).findByCode("D-IMP1").orElseThrow();
        assertEquals("RX", imported.getDrugType());
        assertTrue(imported.isPrescriptionRequired());
        assertFalse(imported.isControlledDrug());
        assertEquals("500 mg", imported.getConcentration());
    }

    @Test
    public void rejectsWorkbookWithInvalidReferencesWithoutPartialInsert() throws Exception {
        long[] references = createReferences("IMP2");
        byte[] bytes = workbookWithTwoRows(references);
        DrugExcelService service = app.injector().instanceOf(DrugExcelService.class);

        DrugExcelService.ImportResult result = service.importWorkbook(new ByteArrayInputStream(bytes));

        assertFalse(result.isSuccessful());
        assertEquals(0, result.getImportedCount());
        assertTrue(result.getErrors().stream().anyMatch(error -> "groupId".equals(error.getField())));
        assertFalse(app.injector().instanceOf(DrugRepository.class).findByCode("D-IMP2-A").isPresent());
    }

    @Test
    public void exportsHeadersAndActiveDrugRowsAsXlsx() throws Exception {
        long[] references = createReferences("EXP1");
        Drug drug = new Drug();
        drug.setCode("D-EXP1");
        drug.setName("Exported medicine");
        drug.setDrugType("OTC");
        drug.setGroupId(references[0]);
        drug.setManufacturerId(references[1]);
        drug.setPrimaryUnitId(references[2]);
        app.injector().instanceOf(DrugRepository.class).create(drug);
        DrugExcelService service = app.injector().instanceOf(DrugExcelService.class);

        byte[] bytes = service.exportWorkbook(service.findDrugsForExport(null, null, null));

        try (org.apache.poi.ss.usermodel.Workbook workbook =
                     WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
            Row header = workbook.getSheetAt(0).getRow(0);
            assertEquals("code", header.getCell(0).getStringCellValue());
            assertEquals("primaryUnitId", header.getCell(9).getStringCellValue());
            assertEquals("D-EXP1", workbook.getSheetAt(0).getRow(1).getCell(0).getStringCellValue());
        }
    }

    private long[] createReferences(String suffix) {
        DrugGroup group = new DrugGroup();
        group.setCode("G-EX-" + suffix);
        group.setName("Excel group " + suffix);
        long groupId = app.injector().instanceOf(DrugGroupRepository.class).create(group).getId();
        Manufacturer manufacturer = new Manufacturer();
        manufacturer.setName("Excel manufacturer " + suffix);
        long manufacturerId = app.injector().instanceOf(ManufacturerRepository.class)
                .create(manufacturer).getId();
        Unit unit = new Unit();
        unit.setCode("EX" + suffix);
        unit.setName("Excel unit " + suffix);
        long unitId = app.injector().instanceOf(UnitRepository.class).create(unit).getId();
        return new long[] {groupId, manufacturerId, unitId};
    }

    private byte[] workbook(long[] refs, String code, String name, String type, boolean withRow)
            throws Exception {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Row header = workbook.createSheet("Drugs").createRow(0);
            addHeaders(header);
            if (withRow) addDrugRow(workbook.getSheetAt(0).createRow(1), refs, code, name, type);
            workbook.write(output);
            return output.toByteArray();
        }
    }

    private byte[] workbookWithTwoRows(long[] refs) throws Exception {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Row header = workbook.createSheet("Drugs").createRow(0);
            addHeaders(header);
            addDrugRow(workbook.getSheetAt(0).createRow(1), refs, "D-IMP2-A", "Valid row", "OTC");
            addDrugRow(workbook.getSheetAt(0).createRow(2),
                    new long[] {9999, refs[1], refs[2]}, "D-IMP2-B", "Invalid row", "OTC");
            workbook.write(output);
            return output.toByteArray();
        }
    }

    private void addHeaders(Row row) {
        String[] headers = {
                "code", "name", "activeIngredient", "concentration", "dosageForm", "storageCondition",
                "barcode", "groupId", "manufacturerId", "primaryUnitId", "drugType",
                "registrationNumber", "description"
        };
        for (int i = 0; i < headers.length; i++) row.createCell(i).setCellValue(headers[i]);
    }

    private void addDrugRow(Row row, long[] refs, String code, String name, String type) {
        row.createCell(0).setCellValue(code);
        row.createCell(1).setCellValue(name);
        row.createCell(3).setCellValue("500 mg");
        row.createCell(7).setCellValue(refs[0]);
        row.createCell(8).setCellValue(refs[1]);
        row.createCell(9).setCellValue(refs[2]);
        row.createCell(10).setCellValue(type);
    }
}
