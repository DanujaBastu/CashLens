package com.example.moneymanager;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class VoiceExpenseTest {

    @Test
    public void parsesDigitRibuanAndClassifiesFood() {
        VoiceExpense result = VoiceExpense.parse("makan ayam geprek 25 ribu");
        assertEquals(25_000L, result.amount);
        assertEquals("Makan ayam geprek", result.title);
        assertEquals("Makanan dan minuman", result.category);
        assertFalse(result.income);
    }

    @Test
    public void parsesDigitJutaanWithThousandsDots() {
        VoiceExpense result = VoiceExpense.parse("beli laptop 8.500.000");
        assertEquals(8_500_000L, result.amount);
        assertEquals("Beli laptop", result.title);
        assertFalse(result.income);
    }

    @Test
    public void parsesSpokenIndonesianHundredThousands() {
        VoiceExpense result = VoiceExpense.parse("bayar kursus seratus lima puluh ribu");
        assertEquals(150_000L, result.amount);
        assertEquals("Bayar kursus", result.title);
        assertEquals("Pendidikan", result.category);
        assertFalse(result.income);
    }

    @Test
    public void parsesSpokenMillionsWithRupiahSuffix() {
        VoiceExpense result = VoiceExpense.parse("bayar spp dua juta rupiah");
        assertEquals(2_000_000L, result.amount);
        assertEquals("Bayar spp", result.title);
        assertEquals("Pendidikan", result.category);
        assertFalse(result.income);
    }

    @Test
    public void distinguishesQuantityUnitFromPrice() {
        VoiceExpense result = VoiceExpense.parse("2 porsi bakso 30 ribu");
        assertEquals(30_000L, result.amount);
        assertEquals("2 porsi bakso", result.title);
        assertFalse(result.income);
    }

    @Test
    public void stripsIntroFillerWordsAndCurrencyPrefix() {
        VoiceExpense result = VoiceExpense.parse("tadi saya beli kopi Rp 18.000");
        assertEquals(18_000L, result.amount);
        assertEquals("Beli kopi", result.title);
        assertEquals("Makanan dan minuman", result.category);
        assertFalse(result.income);
    }

    @Test
    public void classifiesTransportCategory() {
        VoiceExpense result = VoiceExpense.parse("isi bensin 50 ribu");
        assertEquals(50_000L, result.amount);
        assertEquals("Isi bensin", result.title);
        assertEquals("Transportasi", result.category);
        assertFalse(result.income);
    }

    @Test
    public void classifiesShoppingCategory() {
        VoiceExpense result = VoiceExpense.parse("beli sepatu 250 ribu");
        assertEquals(250_000L, result.amount);
        assertEquals("Beli sepatu", result.title);
        assertEquals("Belanja", result.category);
        assertFalse(result.income);
    }

    @Test
    public void classifiesEntertainmentCategory() {
        VoiceExpense result = VoiceExpense.parse("nonton bioskop 45 ribu");
        assertEquals(45_000L, result.amount);
        assertEquals("Nonton bioskop", result.title);
        assertEquals("Hiburan", result.category);
        assertFalse(result.income);
    }

    @Test
    public void classifiesHealthCategory() {
        VoiceExpense result = VoiceExpense.parse("beli obat di apotek 35 ribu");
        assertEquals(35_000L, result.amount);
        assertEquals("Beli obat di apotek", result.title);
        assertEquals("Kesehatan", result.category);
        assertFalse(result.income);
    }

    @Test
    public void returnsZeroAmountWhenMultiplePricesAreAmbiguous() {
        VoiceExpense result = VoiceExpense.parse("kopi 20 ribu dan roti 15 ribu");
        assertEquals(0L, result.amount);
        assertFalse(result.income);
    }

    @Test
    public void detectsSalaryIncomeAndCleansPrefix() {
        VoiceExpense result = VoiceExpense.parse("terima gaji 5 juta");
        assertTrue(result.income);
        assertEquals(5_000_000L, result.amount);
        assertEquals("Gaji", result.title);
        assertEquals("Gaji", result.category);
    }

    @Test
    public void detectsExplicitIncomeFreelance() {
        VoiceExpense result = VoiceExpense.parse("pemasukan freelance desain 750 ribu");
        assertTrue(result.income);
        assertEquals(750_000L, result.amount);
        assertEquals("Freelance desain", result.title);
        assertEquals("Freelance & Usaha", result.category);
    }

    @Test
    public void detectsSpokenAllowanceIncome() {
        VoiceExpense result = VoiceExpense.parse("dapat uang saku seratus lima puluh ribu");
        assertTrue(result.income);
        assertEquals(150_000L, result.amount);
        assertEquals("Uang saku", result.title);
        assertEquals("Uang Saku", result.category);
    }

    @Test
    public void resolvesGiftPurchaseAsExpenseNotIncome() {
        VoiceExpense result = VoiceExpense.parse("beli hadiah ulang tahun 50 ribu");
        assertFalse(result.income);
        assertEquals(50_000L, result.amount);
        assertEquals("Beli hadiah ulang tahun", result.title);
    }

    @Test
    public void parsesIcedCoffeeWithQuantityAsExpense() {
        VoiceExpense result = VoiceExpense.parse("beli es kopi 2 gelas 36 ribu");
        assertFalse(result.income);
        assertEquals(36_000L, result.amount);
        assertEquals("Makanan dan minuman", result.category);
    }

    @Test
    public void resolvesPayingEmployeeSalaryAsExpense() {
        VoiceExpense result = VoiceExpense.parse("bayar gaji karyawan 1 juta");
        assertFalse(result.income);
        assertEquals(1_000_000L, result.amount);
        assertEquals("Bayar gaji karyawan", result.title);
    }

    @Test
    public void detectsIncomeWithLeadingFillerAndAllowanceFromMom() {
        VoiceExpense salary = VoiceExpense.parse("tadi dapat gaji 5 juta");
        assertTrue(salary.income);
        assertEquals(5_000_000L, salary.amount);
        assertEquals("Gaji", salary.title);

        VoiceExpense jajan = VoiceExpense.parse("dapat uang jajan dari ibu 50 ribu");
        assertTrue(jajan.income);
        assertEquals(50_000L, jajan.amount);
        assertEquals("Uang jajan dari ibu", jajan.title);
    }
}
