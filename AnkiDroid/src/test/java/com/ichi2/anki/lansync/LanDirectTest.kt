// SPDX-License-Identifier: GPL-3.0-or-later
// SPDX-FileCopyrightText: 2026 PT123123 <31439216+PT123123@users.noreply.github.com>

package com.ichi2.anki.lansync

import android.content.Context
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * LocalSend-style no-pairing direct mode. The public key is deliberately pinned here byte-for-byte:
 * it must match `anki-gpui/src/lansync/crypto.rs` (DIRECT_IKM / direct_secret / direct_kid), or a
 * phone and the desktop will each be self-consistent and unable to talk to each other.
 */
@RunWith(AndroidJUnit4::class)
class LanDirectTest {
    private lateinit var store: LanStore

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("lan_sync", Context.MODE_PRIVATE).edit { clear() }
        context.getSharedPreferences("lan_sync_secrets", Context.MODE_PRIVATE).edit { clear() }
        store = LanStore(context)
    }

    @Test
    fun `direct secret and kid match the desktop implementation byte for byte`() {
        val secretHex = LanCrypto.directSecret().joinToString("") { "%02x".format(it) }
        assertEquals("db8936f83d33495688f53788531ab78b86d04466a9be9f181cf32733c7c3d398", secretHex)
        assertEquals("b2e4e219", LanCrypto.directKid())
    }

    @Test
    fun `an unpaired peer gets the public outbound key while direct mode is on`() {
        val outbound = store.outboundFor("desktop-never-paired")
        assertNotNull(outbound)
        assertEquals(LanCrypto.directKid(), outbound!!.first)
        assertArrayEquals(LanCrypto.directSecret(), outbound.second)

        // Inbound side: the server accepts the same kid without any trust-table entry.
        assertArrayEquals(LanCrypto.directSecret(), store.secretForKid(LanCrypto.directKid()))
    }

    @Test
    fun `switching direct mode off fails closed again`() {
        store.directMode = false
        assertNull(store.outboundFor("desktop-never-paired"))
        assertNull(store.secretForKid(LanCrypto.directKid()))

        // LanEngine consults the app-global singleton, not the local store above.
        LanStore.instance.directMode = false
        val peer =
            LanDevice("peer-1", "Desktop", "192.168.1.9", 5600, LanSource.UDP, 0L)
        assertNull("paired-only v2 must refuse an unpaired peer", LanEngine.selectMode(peer))
    }

    @Test
    fun `select mode accepts an unpaired v2 peer in direct mode`() {
        LanStore.instance.directMode = true
        val peer =
            LanDevice("peer-1", "Desktop", "192.168.1.9", 5600, LanSource.UDP, 0L)
        assertNotNull("direct mode should allow an unpaired v2 peer", LanEngine.selectMode(peer))
    }
}
