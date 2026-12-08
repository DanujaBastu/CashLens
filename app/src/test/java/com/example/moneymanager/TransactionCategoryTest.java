package com.example.moneymanager;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class TransactionCategoryTest {

    @Test
    public void returnsSeparateCategoriesForExpenseAndIncome() {
        assertArrayEquals(Transaction.CATEGORIES, Transaction.categoriesFor(false));
        assertArrayEquals(Transaction.INCOME_CATEGORIES, Transaction.categoriesFor(true));
        assertTrue(Transaction.isCategoryFor("Gaji", true));
        assertFalse(Transaction.isCategoryFor("Gaji", false));
        assertTrue(Transaction.isCategoryFor("Makanan dan minuman", false));
        assertFalse(Transaction.isCategoryFor("Makanan dan minuman", true));
        assertTrue(Transaction.isCategoryFor(Transaction.OTHER_CATEGORY, true));
        assertTrue(Transaction.isCategoryFor(Transaction.OTHER_CATEGORY, false));
    }

    @Test
    public void combinesAllCategoriesWithoutDuplicatingOther() {
        String[] all = Transaction.allCategories();
        Set<String> unique = new HashSet<>(Arrays.asList(all));
        assertEquals(all.length, unique.size());
        assertEquals(Transaction.CATEGORIES.length + Transaction.INCOME_CATEGORIES.length - 1, all.length);
        assertEquals(Transaction.OTHER_CATEGORY, all[all.length - 1]);
    }

    @Test
    public void displayCategoryHandlesLegacyAndNullSafely() {
        assertEquals("", Transaction.displayCategory(null));
        assertEquals("Makanan dan minuman", Transaction.displayCategory("Makanan"));
        assertEquals("Gaji", Transaction.displayCategory("Gaji"));
    }
}
