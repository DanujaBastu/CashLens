package com.example.moneymanager;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class ReceiptOcrParserTest {

    @Test
    public void parsesGrandTotalWithIndonesianDotSeparator() {
        String receipt = "WARUNG KOPI SURABAYA\n"
                + "KOPI SUSU 22.000\n"
                + "ROTI BAKAR 23.500\n"
                + "GRAND TOTAL Rp 45.500\n"
                + "TUNAI 50.000";
        assertEquals(Long.valueOf(45_500L), ReceiptOcr.findTotal(receipt));
    }

    @Test
    public void parsesTotalBayarWithCommaThousandsAndDecimalCents() {
        String receipt = "MINIMARKET SEJAHTERA\n"
                + "ITEM 3 PCS\n"
                + "TOTAL BAYAR : 45,500.00\n"
                + "KEMBALI : 4,500.00";
        assertEquals(Long.valueOf(45_500L), ReceiptOcr.findTotal(receipt));
    }

    @Test
    public void parsesJumlahLabelWithCommaDecimalCents() {
        String receipt = "APOTEK SEHAT\n"
                + "VITAMIN C 120.000\n"
                + "JUMLAH Rp 120.000,00\n"
                + "TERIMA KASIH";
        assertEquals(Long.valueOf(120_000L), ReceiptOcr.findTotal(receipt));
    }

    @Test
    public void parsesJumlahBayarLabelCaseInsensitive() {
        String receipt = "RESTORAN NUSANTARA\n"
                + "Jumlah Bayar: Rp. 87.500\n";
        assertEquals(Long.valueOf(87_500L), ReceiptOcr.findTotal(receipt));
    }

    @Test
    public void prioritizesGrandTotalOverPlainTotal() {
        String receipt = "TOTAL 10.000\n"
                + "PAJAK 1.000\n"
                + "GRAND TOTAL 11.000";
        assertEquals(Long.valueOf(11_000L), ReceiptOcr.findTotal(receipt));
    }

    @Test
    public void returnsNullWhenNoValidTotalPresent() {
        String receipt = "TERIMA KASIH TELAH BERBELANJA\n"
                + "NO STRUK 998877\n"
                + "KASIR: RINA";
        assertNull(ReceiptOcr.findTotal(receipt));
    }

    @Test
    public void returnsNullForZeroTotalOrNullText() {
        assertNull(ReceiptOcr.findTotal(null));
        assertNull(ReceiptOcr.findTotal(""));
        assertNull(ReceiptOcr.findTotal("TOTAL Rp 0"));
    }
}
