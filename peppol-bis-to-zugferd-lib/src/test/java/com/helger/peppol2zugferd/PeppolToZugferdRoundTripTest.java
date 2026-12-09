/*
 * Copyright (C) 2026 Philip Helger (www.helger.com)
 * philip[at]helger[dot]com
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *         http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.helger.peppol2zugferd;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Locale;

import org.jspecify.annotations.NonNull;
import org.junit.Test;

import com.helger.kaltblut.core.model.EZugferdCountry;
import com.helger.kaltblut.core.source.HybridSource;
import com.helger.zugferd2peppol.EOutputSyntax;
import com.helger.zugferd2peppol.ZugferdToPeppolConverter;
import com.helger.zugferd2peppol.ZugferdToPeppolResult;
import com.helger.zugferd2peppol.ZugferdToPeppolSettings;

/**
 * Round trip test: the created hybrid PDF is converted back to Peppol BIS Billing 3 with
 * zugferd-to-peppol-bis, and the result must be valid.
 *
 * @author Philip Helger
 */
public final class PeppolToZugferdRoundTripTest
{
  private static void _roundTrip (@NonNull final String sPath, final boolean bIsCreditNote) throws Exception
  {
    final PeppolToZugferdResult aResult = PeppolToZugferdConverterTest.convert (sPath);
    assertTrue (aResult.hasPDF ());

    // Back to UBL - the endpoints are part of the CII
    final ZugferdToPeppolSettings aSettings = new ZugferdToPeppolSettings ().setCountry (EZugferdCountry.DE)
                                                                            .setForceUBLConversion (true);
    final ZugferdToPeppolResult aBack = new ZugferdToPeppolConverter (aSettings).convert (HybridSource.fromBytes (aResult.getPDF ()));
    if (aBack.getPeppolResult () != null)
      aBack.getPeppolResult ().forEachFlattened (x -> System.out.println (sPath + ": " + x.getAsString (Locale.ROOT)));
    assertNull (aBack.getRejectionReason ());
    assertEquals (EOutputSyntax.UBL, aBack.getOutputSyntax ());
    assertEquals (Boolean.valueOf (bIsCreditNote), Boolean.valueOf (aBack.isCreditNote ()));
    assertTrue (aBack.isSuccess ());
  }

  @Test
  public void testRoundTrip () throws Exception
  {
    _roundTrip (PeppolToZugferdConverterTest.UBL_INVOICE_S, false);
    _roundTrip (PeppolToZugferdConverterTest.UBL_INVOICE_BASE, false);
    _roundTrip (PeppolToZugferdConverterTest.UBL_CREDITNOTE, true);
  }
}
