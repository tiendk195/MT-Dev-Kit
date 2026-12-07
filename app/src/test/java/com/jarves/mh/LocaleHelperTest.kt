package com.jarves.mh

import com.jarves.mh.ui.LocaleHelper
import com.jarves.mh.ui.theme.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocaleHelperTest {

    @Test
    fun appLanguageResolutionFromCode() {
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode("en"))
        assertEquals(AppLanguage.VIETNAMESE, AppLanguage.fromCode("vi"))
        assertEquals(AppLanguage.CHINESE, AppLanguage.fromCode("zh"))
        assertEquals("vi", LocaleHelper.getLocale("vi")?.language)
        // Languages that were removed fall back to the system default.
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromCode("es"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromCode("ar"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromCode("el"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromCode("system"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromCode(""))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromCode(null))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromCode("unknown_language"))
    }

    @Test
    fun localeHelperGetLocale() {
        assertNull(LocaleHelper.getLocale("system"))
        assertNull(LocaleHelper.getLocale(""))

        val enLocale = LocaleHelper.getLocale("en")
        assertNotNull(enLocale)
        assertEquals("en", enLocale?.language)

        val viLocale = LocaleHelper.getLocale("vi")
        assertNotNull(viLocale)
        assertEquals("vi", viLocale?.language)

        val zhLocale = LocaleHelper.getLocale("zh")
        assertNotNull(zhLocale)
        assertEquals("zh", zhLocale?.language)
    }

    @Test
    fun appLanguageProperties() {
        for (lang in AppLanguage.entries) {
            assertTrue("Display name should not be blank for ${lang.name}", lang.displayName.isNotBlank())
            assertTrue("Native name should not be blank for ${lang.name}", lang.nativeName.isNotBlank())
            assertTrue("Code should not be blank for ${lang.name}", lang.code.isNotBlank())
        }
    }
}
