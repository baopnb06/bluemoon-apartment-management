package com.example.demo.service;

import com.example.demo.repository.BillRepository;
import com.example.demo.security.AccountPrincipal;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.qrcode.QRCodeWriter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;

@Service
public class VietQrService {
    private final ResidentBillingService residentBilling;
    private final BillRepository bills;
    private final boolean enabled;
    private final String bankBin;
    private final String bankName;
    private final String account;
    private final String accountName;

    public VietQrService(ResidentBillingService residentBilling, BillRepository bills,
                         @Value("${payment.qr.enabled}") boolean enabled,
                         @Value("${payment.bank.bin}") String bankBin,
                         @Value("${payment.bank.name}") String bankName,
                         @Value("${payment.bank.account}") String account,
                         @Value("${payment.bank.account-name}") String accountName) {
        this.residentBilling = residentBilling;
        this.bills = bills;
        this.enabled = enabled;
        this.bankBin = bankBin.strip();
        this.bankName = bankName.strip();
        this.account = account.strip();
        this.accountName = accountName.strip();
    }

    @Transactional(readOnly = true)
    public InvoiceQr forResident(AccountPrincipal principal, long invoiceId) {
        var invoice = residentBilling.requireOwnedInvoice(principal, invoiceId);
        BigInteger amount;
        try {
            amount = PaymentLedgerService.payableInvoiceTotal(invoice, bills.findByBillingInvoiceIdOrderById(invoiceId))
                    .toBigIntegerExact();
        } catch (IllegalStateException | IllegalArgumentException | ArithmeticException error) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Hóa đơn không đủ điều kiện thanh toán.");
        }
        if (amount.signum() <= 0 || amount.toString().length() > 13) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Số tiền hóa đơn nằm ngoài định dạng VietQR.");
        }
        if (!enabled) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Thanh toán QR đang tắt.");
        }
        if (!bankBin.matches("[0-9]{6}") || !account.matches("[A-Za-z0-9]{1,19}")
                || bankName.isBlank() || accountName.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Ban quản trị chưa cấu hình đầy đủ tài khoản ngân hàng nhận thanh toán QR.");
        }

        String reference = InvoiceTransferReference.forInvoice(invoiceId);
        String beneficiary = field("00", bankBin) + field("01", account);
        String napas = field("00", "A000000727") + field("01", beneficiary) + field("02", "QRIBFTTA");
        String data = field("00", "01") + field("01", "12") + field("38", napas)
                + field("53", "704") + field("54", amount.toString()) + field("58", "VN")
                + field("62", field("08", reference)) + "6304";
        String payload = data + crc(data);
        return new InvoiceQr(invoice.getInvoiceNumber(), bankBin, bankName, account, accountName,
                amount.toString(), reference, payload, encodePng(payload));
    }

    private static String field(String tag, String value) {
        return tag + String.format(Locale.ROOT, "%02d", value.length()) + value;
    }

    static String crc(String data) {
        int crc = 0xFFFF;
        for (byte value : data.getBytes(StandardCharsets.US_ASCII)) {
            crc ^= (value & 0xFF) << 8;
            for (int bit = 0; bit < 8; bit++) {
                crc = ((crc & 0x8000) != 0 ? (crc << 1) ^ 0x1021 : crc << 1) & 0xFFFF;
            }
        }
        return String.format(Locale.ROOT, "%04X", crc);
    }

    private static String encodePng(String payload) {
        try (var output = new ByteArrayOutputStream()) {
            var matrix = new QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 320, 320,
                    Map.of(EncodeHintType.MARGIN, 4));
            var image = new BufferedImage(matrix.getWidth(), matrix.getHeight(), BufferedImage.TYPE_BYTE_BINARY);
            for (int y = 0; y < matrix.getHeight(); y++) {
                for (int x = 0; x < matrix.getWidth(); x++) {
                    image.setRGB(x, y, matrix.get(x, y) ? 0xFF000000 : 0xFFFFFFFF);
                }
            }
            ImageIO.write(image, "PNG", output);
            return Base64.getEncoder().encodeToString(output.toByteArray());
        } catch (WriterException error) {
            throw new IllegalStateException("Cannot encode invoice QR payload", error);
        } catch (IOException error) {
            throw new UncheckedIOException("Cannot encode invoice QR PNG", error);
        }
    }

    public record InvoiceQr(String invoiceNumber, String bankBin, String bankName, String accountNumber,
                            String accountName, String amount, String transferReference, String payload,
                            String pngBase64) {}
}
