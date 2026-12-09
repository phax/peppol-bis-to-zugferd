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

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.Locale;

import org.jspecify.annotations.NonNull;
import org.junit.Test;

import com.helger.base.io.stream.StreamHelper;
import com.helger.io.file.SimpleFileIO;
import com.helger.io.resource.ClassPathResource;
import com.helger.kaltblut.core.extract.HybridExtractor;
import com.helger.kaltblut.core.inspect.HybridInspector;
import com.helger.kaltblut.core.model.EAFRelationship;
import com.helger.kaltblut.core.model.EZugferdProfile;
import com.helger.kaltblut.core.model.HybridAttachment;
import com.helger.kaltblut.core.model.HybridMetadata;
import com.helger.kaltblut.core.source.HybridSource;
import com.helger.kaltblut.core.source.IHybridSource;
import com.helger.phlox.testfiles.MockPhloxTestFiles;

/**
 * Test class for class {@link PeppolToZugferdConverter}. The inputs are the Peppol BIS Billing 3
 * samples contained in phlox-testfiles.
 *
 * @author Philip Helger
 */
public final class PeppolToZugferdConverterTest
{
  static final String UBL_INVOICE_S = "2017/ubl/invoice/peppol-Vat-category-S.xml";
  static final String UBL_INVOICE_BASE = "2017/ubl/invoice/peppol-base-example.xml";
  static final String UBL_CREDITNOTE = "2017/ubl/creditnote/peppol-base-creditnote-correction.xml";

  /** The Peppol samples have no seller contact (BG-6), which XRechnung requires */
  private static final String NO_SELLER_CONTACT = "BR-DE-2";

  static byte @NonNull [] readBytes (@NonNull final String sPath)
  {
    final byte [] ret = StreamHelper.getAllBytes (new ClassPathResource (MockPhloxTestFiles.BASE_PATH + sPath).getInputStream ());
    assertNotNull (sPath, ret);
    return ret;
  }

  @NonNull
  static PeppolToZugferdResult convert (@NonNull final String sPath) throws Exception
  {
    final PeppolToZugferdSettings aSettings = new PeppolToZugferdSettings ().setDefaultBuyerReference ("04011000-12345-34");
    final PeppolToZugferdResult aResult = new PeppolToZugferdConverter (aSettings).convert (readBytes (sPath));
    if (aResult.getCIIResult () != null)
      aResult.getCIIResult ().forEachFlattened (x -> System.out.println (sPath + ": " + x.getAsString (Locale.ROOT)));
    if (aResult.hasPDF ())
      SimpleFileIO.writeFile (new File ("generated/" + new File (sPath).getName () + ".pdf"), aResult.getPDF ());
    return aResult;
  }

  private static void _assertConvert (@NonNull final String sPath,
                                      final boolean bIsCreditNote,
                                      final String... aAllowedErrorIDs) throws Exception
  {
    final PeppolToZugferdResult aResult = convert (sPath);
    assertNull (aResult.getRejectionReason ());
    assertEquals (Boolean.valueOf (bIsCreditNote), Boolean.valueOf (aResult.isCreditNote ()));
    assertNotNull (aResult.getInputResult ());
    assertTrue (aResult.getInputResult ().toString (), aResult.getInputResult ().containsNoError ());
    assertTrue (aResult.getConversionErrors ().toString (), aResult.getConversionErrors ().containsNoError ());
    assertNotNull (aResult.getCIIResult ());
    if (aAllowedErrorIDs.length == 0)
      assertTrue (aResult.isSuccess ());
    else
    {
      // Only errors that are caused by missing data in the source sample
      assertFalse (aResult.isSuccess ());
      aResult.getCIIResult ().forEachFlattened (x -> {
        if (x.getErrorLevel ().isError ())
          assertTrue (x.getErrorID (), Arrays.asList (aAllowedErrorIDs).contains (x.getErrorID ()));
      });
    }

    // The CII carries the XRechnung Customization ID
    final String sCII = new String (aResult.getCIIXML (), StandardCharsets.UTF_8);
    assertTrue (sCII.contains (new PeppolToZugferdSettings ().getXRechnungCustomizationID ()));
    assertFalse (sCII.contains (PeppolToZugferdConverter.PEPPOL_BIS_BILLING_3_CUSTOMIZATION_ID));

    // The PDF is a valid XRECHNUNG hybrid invoice with exactly that CII
    assertTrue (aResult.hasPDF ());
    assertNotNull (aResult.getHybridResult ());
    assertTrue (aResult.getHybridResult ().getAllFindings ().toString (), aResult.getHybridResult ().isValid ());
    final IHybridSource aSource = HybridSource.fromBytes (aResult.getPDF ());
    final HybridMetadata aMeta = HybridInspector.readMetadata (aSource);
    assertEquals (EZugferdProfile.XRECHNUNG, aMeta.getProfile ());
    assertEquals ("xrechnung.xml", aMeta.getEmbeddedFileName ());
    assertEquals (EAFRelationship.ALTERNATIVE, aMeta.getAFRelationship ());
    assertArrayEquals (aResult.getCIIXML (), HybridExtractor.extractInvoiceXml (aSource));
  }

  @Test
  public void testInvoice () throws Exception
  {
    _assertConvert (UBL_INVOICE_S, false);
    _assertConvert (UBL_INVOICE_BASE, false, NO_SELLER_CONTACT);
    _assertConvert ("2017/ubl/invoice/peppol-base-negative-inv-correction.xml", false, NO_SELLER_CONTACT);
    _assertConvert ("2017/ubl/invoice/peppol-sales-order-example.xml", false, NO_SELLER_CONTACT);
    _assertConvert ("2017/ubl/invoice/peppol-vat-category-E.xml", false, NO_SELLER_CONTACT);
    _assertConvert ("2017/ubl/invoice/peppol-vat-category-Z.xml", false, NO_SELLER_CONTACT);
    // The sample has a relative URL as external document location (BT-124)
    _assertConvert ("2017/ubl/invoice/peppol-Allowance-example.xml", false, NO_SELLER_CONTACT, "BR-TMP-2");
    // XRechnung requires a VAT category rate (BT-119) that the sample does not have for category O
    _assertConvert ("2017/ubl/invoice/peppol-vat-category-O.xml", false, NO_SELLER_CONTACT, "BR-DE-14");
  }

  @Test
  public void testCreditNote () throws Exception
  {
    _assertConvert (UBL_CREDITNOTE, true, NO_SELLER_CONTACT);
  }

  @Test
  public void testAttachment () throws Exception
  {
    // Add an embedded attachment (BG-24) to a valid sample
    final byte [] aAttachment = "Timesheet".getBytes (StandardCharsets.UTF_8);
    final String sUBL = new String (readBytes (UBL_INVOICE_S), StandardCharsets.UTF_8);
    final String sAnchor = "<cac:AccountingSupplierParty>";
    assertTrue (sUBL.contains (sAnchor));
    final String sDocRef = "<cac:AdditionalDocumentReference><cbc:ID>Timesheet</cbc:ID><cac:Attachment>" +
                           "<cbc:EmbeddedDocumentBinaryObject mimeCode=\"text/csv\" filename=\"timesheet.csv\">" +
                           Base64.getEncoder ().encodeToString (aAttachment) +
                           "</cbc:EmbeddedDocumentBinaryObject></cac:Attachment></cac:AdditionalDocumentReference>";

    for (final boolean bEmbedAttachments : new boolean [] { true, false })
    {
      final PeppolToZugferdResult aResult = new PeppolToZugferdConverter (new PeppolToZugferdSettings ().setEmbedAttachments (bEmbedAttachments)).convert (sUBL.replace (sAnchor,
                                                                                                                                                                         sDocRef +
                                                                                                                                                                                  sAnchor)
                                                                                                                                                                .getBytes (StandardCharsets.UTF_8));
      assertTrue (aResult.isSuccess ());

      // The attachment is part of the CII in any case
      assertTrue (new String (aResult.getCIIXML (), StandardCharsets.UTF_8).contains ("filename=\"timesheet.csv\""));

      // ... and optionally a separate file in the PDF
      final IHybridSource aSource = HybridSource.fromBytes (aResult.getPDF ());
      final HybridAttachment aFile = HybridExtractor.listAttachments (aSource)
                                                    .findFirst (x -> "timesheet.csv".equals (x.getName ()));
      if (bEmbedAttachments)
      {
        assertNotNull (aFile);
        assertEquals (EAFRelationship.SUPPLEMENT, aFile.getAFRelationship ());
        assertArrayEquals (aAttachment, aFile.getBytes ());
      }
      else
        assertNull (aFile);
    }
  }

  @Test
  public void testRejected () throws Exception
  {
    final PeppolToZugferdConverter aConverter = new PeppolToZugferdConverter ();

    // Not XML
    PeppolToZugferdResult aResult = aConverter.convert ("no xml".getBytes (StandardCharsets.UTF_8));
    assertNotNull (aResult.getRejectionReason ());
    assertFalse (aResult.hasPDF ());
    assertFalse (aResult.isSuccess ());

    // Not UBL
    aResult = aConverter.convert ("<root xmlns='urn:example'/>".getBytes (StandardCharsets.UTF_8));
    assertNotNull (aResult.getRejectionReason ());
    assertFalse (aResult.hasPDF ());

    // A UBL that is not Peppol BIS Billing 3
    final String sUBL = new String (readBytes (UBL_INVOICE_S), StandardCharsets.UTF_8);
    assertTrue (sUBL.contains (PeppolToZugferdConverter.PEPPOL_BIS_BILLING_3_CUSTOMIZATION_ID));
    aResult = aConverter.convert (sUBL.replace (PeppolToZugferdConverter.PEPPOL_BIS_BILLING_3_CUSTOMIZATION_ID,
                                                "urn:cen.eu:en16931:2017")
                                      .getBytes (StandardCharsets.UTF_8));
    assertNotNull (aResult.getRejectionReason ());
    assertFalse (aResult.hasPDF ());
  }

  @Test
  public void testUnknownXRechnungVersion () throws Exception
  {
    final PeppolToZugferdResult aResult = new PeppolToZugferdConverter (new PeppolToZugferdSettings ().setXRechnungVersion ("9.9")).convert (readBytes (UBL_INVOICE_S));
    assertNotNull (aResult.getRejectionReason ());
    assertTrue (aResult.getRejectionReason (), aResult.getRejectionReason ().contains ("xrechnung_9.9"));
    assertFalse (aResult.hasPDF ());
  }
}
