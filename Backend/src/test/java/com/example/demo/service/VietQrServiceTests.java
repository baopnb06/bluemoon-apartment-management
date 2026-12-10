package com.example.demo.service;

import com.example.demo.entity.Bill;
import com.example.demo.entity.Invoice;
import com.example.demo.enums.BillStatus;
import com.example.demo.enums.FeeObligation;
import com.example.demo.enums.InvoiceStatus;
import com.example.demo.repository.BillRepository;
import com.example.demo.security.AccountPrincipal;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.http.HttpStatus.*;

class VietQrServiceTests {
    private final ResidentBillingService billing = mock(ResidentBillingService.class);
    private final BillRepository bills = mock(BillRepository.class);
    private final AccountPrincipal resident = new AccountPrincipal(2L, 3L, "resident", "USER", true);
    private final Invoice invoice = new Invoice();
    private final Bill bill = new Bill();
    private final VietQrService qr = service(true, "000001234567");

    @BeforeEach
    void setup() {
        invoice.setId(42L);
        invoice.setInvoiceNumber("INV-QR-QA");
        invoice.setStatus(InvoiceStatus.ISSUED);
        invoice.setTotalAmount(BigDecimal.valueOf(180000));
        bill.setAmountDue(invoice.getTotalAmount());
        bill.setStatus(BillStatus.UNPAID);
        bill.setObligation(FeeObligation.MANDATORY);
        when(billing.requireOwnedInvoice(resident, 42L)).thenReturn(invoice);
        when(bills.findByBillingInvoiceIdOrderById(42L)).thenReturn(List.of(bill));
    }

    @Test
    void pngDecodesIntoExpectedNapasFieldsAndCrc() throws Exception {
        var result = qr.forResident(resident, 42L);
        var image = ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(result.pngBase64())));
        int width = image.getWidth();
        int height = image.getHeight();
        var source = new RGBLuminanceSource(width, height, image.getRGB(0, 0, width, height, null, 0, width));
        var decoded = new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(source)));
        assertEquals("00020101021238560010A0000007270126000697040301120000012345670208QRIBFTTA"
                + "530370454061800005802VN62100806BMHD426304", result.payload().substring(0, result.payload().length() - 4));
        assertEquals(result.payload(), decoded.getText());
        assertEquals("2E2E", VietQrService.crc("00020101021238570010A0000007270127000697040301130011012345678"
                + "0208QRIBFTTA530370454061800005802VN62340107NPS68690819thanh toan don hang6304"));
        assertEquals("000001234567", result.accountNumber());
        assertEquals("180000", result.amount());
        assertEquals("BMHD42", result.transferReference());
        assertEquals(result, qr.forResident(resident, 42L));
        assertEquals(InvoiceStatus.ISSUED, invoice.getStatus());
        assertEquals(BillStatus.UNPAID, bill.getStatus());
    }

    @ParameterizedTest
    @EnumSource(value = InvoiceStatus.class, names = {"DRAFT", "PAID", "CANCELLED"})
    void rejectsNonPayableInvoices(InvoiceStatus status) {
        invoice.setStatus(status);
        assertEquals(CONFLICT, assertThrows(ResponseStatusException.class, () -> qr.forResident(resident, 42L)).getStatusCode());
    }

    @Test
    void rejectsMissingConfigurationAndDisabledPayments() {
        var missing = assertThrows(ResponseStatusException.class, () -> service(true, "").forResident(resident, 42L));
        assertEquals(SERVICE_UNAVAILABLE, missing.getStatusCode());
        assertTrue(missing.getReason().contains("chưa cấu hình"));
        var disabled = assertThrows(ResponseStatusException.class, () -> service(false, "1234").forResident(resident, 42L));
        assertEquals(SERVICE_UNAVAILABLE, disabled.getStatusCode());
        assertTrue(disabled.getReason().contains("đang tắt"));
    }

    @Test
    void requiresOneUnambiguousReference() {
        assertEquals(42L, InvoiceTransferReference.findInvoiceId("NAPAS: bmhd42 - da nhan"));
        assertThrows(ResponseStatusException.class, () -> InvoiceTransferReference.findInvoiceId("BMHD42 BMHD43"));
        assertThrows(ResponseStatusException.class, () -> InvoiceTransferReference.findInvoiceId("XBMHD42"));
        assertThrows(ResponseStatusException.class, () -> InvoiceTransferReference.findInvoiceId("BMHD9223372036854775808"));
    }

    private VietQrService service(boolean enabled, String account) {
        return new VietQrService(billing, bills, enabled, "970403", "Ngân hàng QA", account, "Tài khoản QA");
    }
}
