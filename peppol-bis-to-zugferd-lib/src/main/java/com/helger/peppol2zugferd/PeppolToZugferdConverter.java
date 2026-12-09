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

import java.io.IOException;
import java.util.List;

import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.Document;

import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.io.nonblocking.NonBlockingByteArrayOutputStream;
import com.helger.cii.d16b.CIID16BCrossIndustryInvoiceTypeMarshaller;
import com.helger.diagnostics.error.list.ErrorList;
import com.helger.en16931.ubl2cii.en2017.UBL21CreditNoteToCIID16BConverter;
import com.helger.en16931.ubl2cii.en2017.UBL21InvoiceToCIID16BConverter;
import com.helger.jaxb.validation.WrappedCollectingValidationEventHandler;
import com.helger.kaltblut.core.source.HybridSource;
import com.helger.kaltblut.core.validate.HybridValidationResult;
import com.helger.kaltblut.core.validate.HybridValidator;
import com.helger.pdflayout.pdfa.EPdfALevel;
import com.helger.phive.api.executorset.IValidationExecutorSet;
import com.helger.phive.api.result.ValidationResultList;
import com.helger.phive.xml.source.IValidationSourceXML;
import com.helger.phlox.api.model.PhloxInvoice;
import com.helger.phlox.cii.CiiInvoiceReader;
import com.helger.phlox.pdf.EFacturXConformanceLevel;
import com.helger.phlox.pdf.PdfEmbeddedSource;
import com.helger.phlox.pdf.PdfInvoiceWriter;
import com.helger.phlox.pdf.PdfRenderContext;
import com.helger.ubl21.UBL21Marshaller;
import com.helger.xml.serialize.read.DOMReader;

import oasis.names.specification.ubl.schema.xsd.creditnote_21.CreditNoteType;
import oasis.names.specification.ubl.schema.xsd.invoice_21.InvoiceType;
import un.unece.uncefact.data.standard.crossindustryinvoice._100.CrossIndustryInvoiceType;
import un.unece.uncefact.data.standard.reusableaggregatebusinessinformationentity._100.DocumentContextParameterType;
import un.unece.uncefact.data.standard.reusableaggregatebusinessinformationentity._100.ExchangedDocumentContextType;
import un.unece.uncefact.data.standard.reusableaggregatebusinessinformationentity._100.HeaderTradeAgreementType;
import un.unece.uncefact.data.standard.unqualifieddatatype._100.TextType;

/**
 * Converts a Peppol BIS Billing 3 UBL Invoice or Credit Note to a ZUGFeRD / Factur-X hybrid invoice
 * (PDF/A-3 with an embedded CII XML) with the profile XRECHNUNG.
 * <ol>
 * <li>Read the UBL and validate it with phive-rules-peppol</li>
 * <li>Convert it to CII D16B with en16931-ubl2cii and set the XRechnung Customization ID</li>
 * <li>Validate the CII with phive-rules-xrechnung</li>
 * <li>Render the PDF/A-3 with phlox and embed the CII as <code>xrechnung.xml</code></li>
 * <li>Validate the PDF with kaltblut</li>
 * </ol>
 *
 * @author Philip Helger
 */
public class PeppolToZugferdConverter
{
  /** BT-24 of Peppol BIS Billing 3 */
  public static final String PEPPOL_BIS_BILLING_3_CUSTOMIZATION_ID = "urn:cen.eu:en16931:2017#compliant#urn:fdc:peppol.eu:2017:poacc:billing:3.0";
  /** The namespace URI of a UBL 2.1 Invoice */
  public static final String UBL_INVOICE_NS = "urn:oasis:names:specification:ubl:schema:xsd:Invoice-2";
  /** The namespace URI of a UBL 2.1 Credit Note */
  public static final String UBL_CREDITNOTE_NS = "urn:oasis:names:specification:ubl:schema:xsd:CreditNote-2";
  /** The PDF/A level of the created PDF */
  public static final EPdfALevel PDFA_LEVEL = EPdfALevel.PDF_A_3B;

  private static final Logger LOGGER = LoggerFactory.getLogger (PeppolToZugferdConverter.class);

  private final PeppolToZugferdSettings m_aSettings;

  /**
   * Constructor using default settings.
   */
  public PeppolToZugferdConverter ()
  {
    this (new PeppolToZugferdSettings ());
  }

  /**
   * Constructor.
   *
   * @param aSettings
   *        The settings to use. May not be <code>null</code>.
   */
  public PeppolToZugferdConverter (@NonNull final PeppolToZugferdSettings aSettings)
  {
    ValueEnforcer.notNull (aSettings, "Settings");
    m_aSettings = aSettings;
  }

  /**
   * @return The settings used by this converter. Never <code>null</code>.
   */
  @NonNull
  public final PeppolToZugferdSettings getSettings ()
  {
    return m_aSettings;
  }

  private static void _setContextParameter (@NonNull final List <DocumentContextParameterType> aList,
                                            @NonNull final String sID)
  {
    aList.clear ();
    final DocumentContextParameterType aDCP = new DocumentContextParameterType ();
    aDCP.setID (sID);
    aList.add (aDCP);
  }

  /**
   * Set the XRechnung identifiers and apply the configured fallback values.
   *
   * @param aCII
   *        The CII created from the UBL. May not be <code>null</code>.
   */
  private void _enrichCII (@NonNull final CrossIndustryInvoiceType aCII)
  {
    ExchangedDocumentContextType aContext = aCII.getExchangedDocumentContext ();
    if (aContext == null)
    {
      aContext = new ExchangedDocumentContextType ();
      aCII.setExchangedDocumentContext (aContext);
    }
    final String sCustomizationID = m_aSettings.getXRechnungCustomizationID ();
    // BT-24
    _setContextParameter (aContext.getGuidelineSpecifiedDocumentContextParameter (), sCustomizationID);
    // BT-23
    _setContextParameter (aContext.getBusinessProcessSpecifiedDocumentContextParameter (), sCustomizationID);

    // XRechnung requires the buyer reference - a purchase order reference is not enough
    final HeaderTradeAgreementType aAgreement = aCII.getSupplyChainTradeTransaction ()
                                                    .getApplicableHeaderTradeAgreement ();
    if (aAgreement.getBuyerReference () == null && m_aSettings.getDefaultBuyerReference () != null)
    {
      final TextType aBuyerReference = new TextType ();
      aBuyerReference.setValue (m_aSettings.getDefaultBuyerReference ());
      aAgreement.setBuyerReference (aBuyerReference);
    }
  }

  /**
   * Run the whole conversion.
   *
   * @param aUBLXML
   *        The Peppol BIS Billing 3 UBL Invoice or Credit Note. May not be <code>null</code>.
   * @return The result object. Never <code>null</code>.
   * @throws IOException
   *         If reading the created PDF for its validation fails
   */
  @NonNull
  public PeppolToZugferdResult convert (final byte @NonNull [] aUBLXML) throws IOException
  {
    ValueEnforcer.notNull (aUBLXML, "UBLXML");

    final ErrorList aConversionErrors = new ErrorList ();

    // 1. Read the UBL
    final Document aUBLDoc = DOMReader.readXMLDOM (aUBLXML);
    if (aUBLDoc == null)
      return new PeppolToZugferdResult ("The input is not well-formed XML",
                                        false,
                                        null,
                                        aConversionErrors,
                                        null,
                                        null,
                                        null,
                                        null);
    final String sNamespaceURI = aUBLDoc.getDocumentElement ().getNamespaceURI ();
    final boolean bIsCreditNote;
    final InvoiceType aInvoice;
    final CreditNoteType aCreditNote;
    final String sCustomizationID;
    if (UBL_INVOICE_NS.equals (sNamespaceURI))
    {
      bIsCreditNote = false;
      aInvoice = UBL21Marshaller.invoice ()
                                .setValidationEventHandler (new WrappedCollectingValidationEventHandler (aConversionErrors))
                                .read (aUBLDoc);
      aCreditNote = null;
      sCustomizationID = aInvoice == null ? null : aInvoice.getCustomizationIDValue ();
    }
    else
      if (UBL_CREDITNOTE_NS.equals (sNamespaceURI))
      {
        bIsCreditNote = true;
        aInvoice = null;
        aCreditNote = UBL21Marshaller.creditNote ()
                                     .setValidationEventHandler (new WrappedCollectingValidationEventHandler (aConversionErrors))
                                     .read (aUBLDoc);
        sCustomizationID = aCreditNote == null ? null : aCreditNote.getCustomizationIDValue ();
      }
      else
        return new PeppolToZugferdResult ("The input is neither a UBL 2.1 Invoice nor a UBL 2.1 Credit Note",
                                          false,
                                          null,
                                          aConversionErrors,
                                          null,
                                          null,
                                          null,
                                          null);
    if (aInvoice == null && aCreditNote == null)
      return new PeppolToZugferdResult ("The input is not a valid UBL 2.1 document",
                                        bIsCreditNote,
                                        null,
                                        aConversionErrors,
                                        null,
                                        null,
                                        null,
                                        null);
    if (!PEPPOL_BIS_BILLING_3_CUSTOMIZATION_ID.equals (sCustomizationID))
      return new PeppolToZugferdResult ("The Customization ID '" +
                                        sCustomizationID +
                                        "' is not the one of Peppol BIS Billing 3 ('" +
                                        PEPPOL_BIS_BILLING_3_CUSTOMIZATION_ID +
                                        "')",
                                        bIsCreditNote,
                                        null,
                                        aConversionErrors,
                                        null,
                                        null,
                                        null,
                                        null);

    // 2. Validate the input
    ValidationResultList aInputResult = null;
    if (m_aSettings.isValidateInput ())
      aInputResult = PeppolBisBillingValidator.validate (aUBLXML, bIsCreditNote);

    // 3. Convert UBL to CII
    final CrossIndustryInvoiceType aCII = bIsCreditNote ? UBL21CreditNoteToCIID16BConverter.convertToCrossIndustryInvoice (aCreditNote,
                                                                                                                         aConversionErrors)
                                                        : UBL21InvoiceToCIID16BConverter.convertToCrossIndustryInvoice (aInvoice,
                                                                                                                       aConversionErrors);
    if (aCII == null)
      return new PeppolToZugferdResult ("The UBL to CII conversion failed",
                                        bIsCreditNote,
                                        aInputResult,
                                        aConversionErrors,
                                        null,
                                        null,
                                        null,
                                        null);

    // 4. Set the XRechnung identifiers
    _enrichCII (aCII);

    final byte [] aCIIXML = new CIID16BCrossIndustryInvoiceTypeMarshaller ().setFormattedOutput (true)
                                                                            .getAsBytes (aCII);
    if (aCIIXML == null)
      return new PeppolToZugferdResult ("Failed to serialize the CII document",
                                        bIsCreditNote,
                                        aInputResult,
                                        aConversionErrors,
                                        null,
                                        null,
                                        null,
                                        null);

    // 5. Validate the CII
    ValidationResultList aCIIResult = null;
    if (m_aSettings.isValidateResult ())
    {
      final Document aCIIDoc = DOMReader.readXMLDOM (aCIIXML);
      final IValidationExecutorSet <IValidationSourceXML> aVES = aCIIDoc == null ? null
                                                                                 : XRechnungCIIValidator.getValidationExecutorSet (aCIIDoc);
      if (aVES == null)
        return new PeppolToZugferdResult ("No validation rules are available for the Customization ID '" +
                                          m_aSettings.getXRechnungCustomizationID () +
                                          "'",
                                          bIsCreditNote,
                                          aInputResult,
                                          aConversionErrors,
                                          aCIIXML,
                                          null,
                                          null,
                                          null);
      aCIIResult = XRechnungCIIValidator.validate (aVES, aCIIDoc);
    }

    // 6. Render the hybrid PDF
    final byte [] aPDF;
    try
    {
      final PhloxInvoice aPhloxInvoice = CiiInvoiceReader.fromD16B ().readCrossIndustryInvoice (aCII, aConversionErrors);
      final PdfRenderContext aCtx = new PdfRenderContext ().setFontFamily (m_aSettings.getFontFamily ())
                                                           .setPdfALevel (PDFA_LEVEL)
                                                           .setEmbeddedSource (PdfEmbeddedSource.ofFacturX (aCIIXML)
                                                                                                .withConformanceLevel (EFacturXConformanceLevel.XRECHNUNG))
                                                           .setEmbedAttachments (m_aSettings.isEmbedAttachments ());
      final NonBlockingByteArrayOutputStream aBAOS = new NonBlockingByteArrayOutputStream ();
      new PdfInvoiceWriter ().writeTo (aPhloxInvoice, aCtx, aBAOS);
      aPDF = aBAOS.toByteArray ();
    }
    catch (final Exception ex)
    {
      LOGGER.error ("Failed to create the PDF", ex);
      return new PeppolToZugferdResult ("Failed to create the PDF: " + ex.getMessage (),
                                        bIsCreditNote,
                                        aInputResult,
                                        aConversionErrors,
                                        aCIIXML,
                                        aCIIResult,
                                        null,
                                        null);
    }

    // 7. Validate the PDF
    HybridValidationResult aHybridResult = null;
    if (m_aSettings.isValidateResult ())
    {
      final HybridValidator aHybridValidator = new HybridValidator ();
      // The created PDF must be valid without any relaxation
      aHybridValidator.getSettings ()
                      .setCountry (m_aSettings.getCountry ())
                      .setCheckPdfA3 (m_aSettings.isCheckPdfA3 ())
                      .setApplyDeDowngrade (false);
      aHybridResult = aHybridValidator.validate (HybridSource.fromBytes (aPDF));
    }

    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("Created a hybrid PDF of " + aPDF.length + " bytes");
    return new PeppolToZugferdResult (null,
                                      bIsCreditNote,
                                      aInputResult,
                                      aConversionErrors,
                                      aCIIXML,
                                      aCIIResult,
                                      aPDF,
                                      aHybridResult);
  }
}
