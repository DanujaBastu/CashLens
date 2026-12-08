package com.example.moneymanager;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class TransactionLocationTest {

    @Test
    public void validatesSurabayaCoordinates() {
        assertTrue(TransactionLocation.valid(-7.2575, 112.7521));
        TransactionLocation loc = new TransactionLocation("Surabaya", -7.2575, 112.7521);
        assertTrue(loc.hasPin());
        assertEquals(Double.valueOf(-7.2575), loc.latitude);
        assertEquals(Double.valueOf(112.7521), loc.longitude);
    }

    @Test
    public void validatesBaliCoordinates() {
        assertTrue(TransactionLocation.valid(-8.4095, 115.1889));
        TransactionLocation loc = new TransactionLocation("Denpasar, Bali", -8.4095, 115.1889);
        assertTrue(loc.hasPin());
    }

    @Test
    public void acceptsExactWebMercatorBoundaryValues() {
        assertTrue(TransactionLocation.valid(85.05112878, 180.0));
        assertTrue(TransactionLocation.valid(-85.05112878, -180.0));
    }

    @Test
    public void rejectsLatitudeOutsideWebMercatorLimit() {
        assertFalse(TransactionLocation.valid(85.05112879, 112.7521));
        assertFalse(TransactionLocation.valid(-85.05112879, 112.7521));
        assertFalse(TransactionLocation.valid(90.0, 0.0));
    }

    @Test
    public void rejectsLongitudeOutsideValidRange() {
        assertFalse(TransactionLocation.valid(-7.2575, 180.0001));
        assertFalse(TransactionLocation.valid(-7.2575, -180.5));
    }

    @Test
    public void rejectsNullAndNonFiniteCoordinates() {
        assertFalse(TransactionLocation.valid(null, 112.7521));
        assertFalse(TransactionLocation.valid(-7.2575, null));
        assertFalse(TransactionLocation.valid(Double.NaN, 112.7521));
        assertFalse(TransactionLocation.valid(-7.2575, Double.POSITIVE_INFINITY));
        assertFalse(TransactionLocation.valid(Double.NEGATIVE_INFINITY, 0.0));
    }

    @Test
    public void sanitizesInvalidCoordinatesAndTrimsLabelInConstructor() {
        TransactionLocation loc = new TransactionLocation("  Tunjungan Plaza  ", 95.0, 200.0);
        assertEquals("Tunjungan Plaza", loc.label);
        assertFalse(loc.hasPin());
        assertNull(loc.latitude);
        assertNull(loc.longitude);
    }
}
