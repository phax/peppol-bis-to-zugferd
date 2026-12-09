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

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.Nonempty;
import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.font.roboto.EFontResourceRoboto;
import com.helger.kaltblut.core.model.EZugferdCountry;
import com.helger.phlox.pdf.EFacturXConformanceLevel;
import com.helger.phlox.pdf.PdfFontFamily;

/**
 * Settings for {@link PeppolToZugferdConverter}.
 *
 * @author Philip Helger
 */
@NotThreadSafe
public final class PeppolToZugferdSettings
{
  /**
   * Default value for {@link #getXRechnungVersion()}.
   */
  public static final String DEFAULT_XRECHNUNG_VERSION = "3.0";
  /**
   * Default value for {@link #isValidateInput()}.
   */
  public static final boolean DEFAULT_VALIDATE_INPUT = true;
  /**
   * Default value for {@link #isValidateResult()}.
   */
  public static final boolean DEFAULT_VALIDATE_RESULT = true;
  /**
   * Default value for {@link #isCheckPdfA3()}.
   */
  public static final boolean DEFAULT_CHECK_PDFA3 = true;
  /**
   * Default value for {@link #isEmbedAttachments()}.
   */
  public static final boolean DEFAULT_EMBED_ATTACHMENTS = true;

  private String m_sXRechnungVersion = DEFAULT_XRECHNUNG_VERSION;
  private boolean m_bValidateInput = DEFAULT_VALIDATE_INPUT;
  private boolean m_bValidateResult = DEFAULT_VALIDATE_RESULT;
  private EZugferdCountry m_eCountry = EZugferdCountry.DE;
  private boolean m_bCheckPdfA3 = DEFAULT_CHECK_PDFA3;
  private boolean m_bEmbedAttachments = DEFAULT_EMBED_ATTACHMENTS;
  private PdfFontFamily m_aFontFamily = PdfFontFamily.of (EFontResourceRoboto.ROBOTO_NORMAL,
                                                          EFontResourceRoboto.ROBOTO_BOLD,
                                                          EFontResourceRoboto.ROBOTO_NORMAL_ITALIC,
                                                          EFontResourceRoboto.ROBOTO_BOLD_ITALIC);
  private String m_sDefaultBuyerReference;

  /**
   * Constructor using all default values.
   */
  public PeppolToZugferdSettings ()
  {}

  /**
   * @return The XRechnung version that is part of the Customization ID of the created CII (e.g.
   *         <code>3.0</code>). Never <code>null</code> nor empty.
   */
  @NonNull
  @Nonempty
  public String getXRechnungVersion ()
  {
    return m_sXRechnungVersion;
  }

  /**
   * Set the XRechnung version that is part of the Customization ID of the created CII. The
   * validation rules of the CII are determined from it, so validation rules for that version must
   * be available.
   *
   * @param sXRechnungVersion
   *        The version, e.g. <code>3.0</code>. May neither be <code>null</code> nor empty.
   * @return this for chaining
   */
  @NonNull
  public PeppolToZugferdSettings setXRechnungVersion (@NonNull @Nonempty final String sXRechnungVersion)
  {
    ValueEnforcer.notEmpty (sXRechnungVersion, "XRechnungVersion");
    m_sXRechnungVersion = sXRechnungVersion;
    return this;
  }

  /**
   * @return The Customization ID (BT-24) of the created CII, based on
   *         {@link #getXRechnungVersion()}. It is also used as the Business process type (BT-23).
   *         Never <code>null</code>.
   */
  @NonNull
  @Nonempty
  public String getXRechnungCustomizationID ()
  {
    return EFacturXConformanceLevel.XRECHNUNG.getSpecificationIdentifier () + m_sXRechnungVersion;
  }

  /**
   * @return <code>true</code> if the incoming UBL is validated against Peppol BIS Billing 3.
   */
  public boolean isValidateInput ()
  {
    return m_bValidateInput;
  }

  /**
   * Enable or disable the validation of the incoming UBL against Peppol BIS Billing 3.
   *
   * @param bValidateInput
   *        <code>true</code> to validate.
   * @return this for chaining
   */
  @NonNull
  public PeppolToZugferdSettings setValidateInput (final boolean bValidateInput)
  {
    m_bValidateInput = bValidateInput;
    return this;
  }

  /**
   * @return <code>true</code> if the created CII is validated against the XRechnung rules and the
   *         created PDF is validated with kaltblut.
   */
  public boolean isValidateResult ()
  {
    return m_bValidateResult;
  }

  /**
   * Enable or disable the validation of the created CII (XRechnung rules) and of the created PDF
   * (kaltblut).
   *
   * @param bValidateResult
   *        <code>true</code> to validate.
   * @return this for chaining
   */
  @NonNull
  public PeppolToZugferdSettings setValidateResult (final boolean bValidateResult)
  {
    m_bValidateResult = bValidateResult;
    return this;
  }

  /**
   * @return The country for the country-specific kaltblut carrier rules of the created PDF. Never
   *         <code>null</code>. Default is {@link EZugferdCountry#DE}.
   */
  @NonNull
  public EZugferdCountry getCountry ()
  {
    return m_eCountry;
  }

  /**
   * Set the country for the country-specific kaltblut carrier rules of the created PDF.
   *
   * @param eCountry
   *        The country. May not be <code>null</code>.
   * @return this for chaining
   */
  @NonNull
  public PeppolToZugferdSettings setCountry (@NonNull final EZugferdCountry eCountry)
  {
    ValueEnforcer.notNull (eCountry, "Country");
    m_eCountry = eCountry;
    return this;
  }

  /**
   * @return <code>true</code> if the PDF/A-3 conformance of the created PDF should be checked.
   */
  public boolean isCheckPdfA3 ()
  {
    return m_bCheckPdfA3;
  }

  /**
   * Enable or disable the PDF/A-3 check of the created PDF. It requires
   * <code>kaltblut-verapdf</code> on the classpath.
   *
   * @param bCheckPdfA3
   *        <code>true</code> to check PDF/A-3.
   * @return this for chaining
   */
  @NonNull
  public PeppolToZugferdSettings setCheckPdfA3 (final boolean bCheckPdfA3)
  {
    m_bCheckPdfA3 = bCheckPdfA3;
    return this;
  }

  /**
   * @return <code>true</code> if the embedded attachments of the invoice (BG-24) are also embedded
   *         as separate files into the PDF.
   */
  public boolean isEmbedAttachments ()
  {
    return m_bEmbedAttachments;
  }

  /**
   * Enable or disable embedding the attachments of the invoice (BG-24) as separate files
   * (AFRelationship <code>Supplement</code>) into the PDF. They are part of the embedded CII in any
   * case.
   *
   * @param bEmbedAttachments
   *        <code>true</code> to embed them.
   * @return this for chaining
   */
  @NonNull
  public PeppolToZugferdSettings setEmbedAttachments (final boolean bEmbedAttachments)
  {
    m_bEmbedAttachments = bEmbedAttachments;
    return this;
  }

  /**
   * @return The font family used to render the PDF. Never <code>null</code>. Default is Roboto.
   */
  @NonNull
  public PdfFontFamily getFontFamily ()
  {
    return m_aFontFamily;
  }

  /**
   * Set the font family used to render the PDF. PDF/A requires embedded fonts, so
   * {@link PdfFontFamily#STANDARD} cannot be used.
   *
   * @param aFontFamily
   *        The font family. May not be <code>null</code>.
   * @return this for chaining
   */
  @NonNull
  public PeppolToZugferdSettings setFontFamily (@NonNull final PdfFontFamily aFontFamily)
  {
    ValueEnforcer.notNull (aFontFamily, "FontFamily");
    m_aFontFamily = aFontFamily;
    return this;
  }

  /**
   * @return The default buyer reference or <code>null</code>.
   */
  @Nullable
  public String getDefaultBuyerReference ()
  {
    return m_sDefaultBuyerReference;
  }

  /**
   * Set the buyer reference (BT-10, in Germany usually the Leitweg-ID) to use if the invoice has
   * none. XRechnung requires it, while Peppol BIS Billing 3 also accepts a purchase order reference
   * (BT-13) instead.
   *
   * @param sDefaultBuyerReference
   *        The default value. May be <code>null</code>.
   * @return this for chaining
   */
  @NonNull
  public PeppolToZugferdSettings setDefaultBuyerReference (@Nullable final String sDefaultBuyerReference)
  {
    m_sDefaultBuyerReference = sDefaultBuyerReference;
    return this;
  }
}
