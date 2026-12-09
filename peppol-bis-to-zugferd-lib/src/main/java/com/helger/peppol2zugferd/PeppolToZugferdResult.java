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

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.diagnostics.error.list.ErrorList;
import com.helger.kaltblut.core.validate.HybridValidationResult;
import com.helger.phive.api.result.ValidationResultList;

/**
 * The result of {@link PeppolToZugferdConverter#convert(byte[])}.
 *
 * @author Philip Helger
 */
@Immutable
public final class PeppolToZugferdResult
{
  private final String m_sRejectionReason;
  private final boolean m_bCreditNote;
  private final ValidationResultList m_aInputResult;
  private final ErrorList m_aConversionErrors;
  private final byte [] m_aCIIXML;
  private final ValidationResultList m_aCIIResult;
  private final byte [] m_aPDF;
  private final HybridValidationResult m_aHybridResult;

  /**
   * Constructor.
   *
   * @param sRejectionReason
   *        The reason why the processing stopped. May be <code>null</code>.
   * @param bCreditNote
   *        <code>true</code> if the input is a UBL Credit Note.
   * @param aInputResult
   *        The Peppol BIS Billing 3 validation result of the input. May be <code>null</code>.
   * @param aConversionErrors
   *        The conversion errors. May not be <code>null</code>.
   * @param aCIIXML
   *        The created CII XML. May be <code>null</code>.
   * @param aCIIResult
   *        The XRechnung validation result of the CII. May be <code>null</code>.
   * @param aPDF
   *        The created hybrid PDF. May be <code>null</code>.
   * @param aHybridResult
   *        The kaltblut validation result of the created PDF. May be <code>null</code>.
   */
  public PeppolToZugferdResult (@Nullable final String sRejectionReason,
                                final boolean bCreditNote,
                                @Nullable final ValidationResultList aInputResult,
                                @NonNull final ErrorList aConversionErrors,
                                final byte @Nullable [] aCIIXML,
                                @Nullable final ValidationResultList aCIIResult,
                                final byte @Nullable [] aPDF,
                                @Nullable final HybridValidationResult aHybridResult)
  {
    ValueEnforcer.notNull (aConversionErrors, "ConversionErrors");
    m_sRejectionReason = sRejectionReason;
    m_bCreditNote = bCreditNote;
    m_aInputResult = aInputResult;
    m_aConversionErrors = aConversionErrors;
    m_aCIIXML = aCIIXML;
    m_aCIIResult = aCIIResult;
    m_aPDF = aPDF;
    m_aHybridResult = aHybridResult;
  }

  /**
   * @return The reason why the processing stopped (e.g. not a Peppol BIS Billing 3 document) or
   *         <code>null</code> if it did not stop.
   */
  @Nullable
  public String getRejectionReason ()
  {
    return m_sRejectionReason;
  }

  /**
   * @return <code>true</code> if the input is a UBL Credit Note, <code>false</code> if it is a UBL
   *         Invoice or could not be read.
   */
  public boolean isCreditNote ()
  {
    return m_bCreditNote;
  }

  /**
   * @return The Peppol BIS Billing 3 validation result of the input or <code>null</code> if the
   *         input was not validated.
   */
  @Nullable
  public ValidationResultList getInputResult ()
  {
    return m_aInputResult;
  }

  /**
   * @return The errors and warnings of reading the UBL, of the UBL to CII conversion and of reading
   *         the CII for rendering. Never <code>null</code>.
   */
  @NonNull
  public ErrorList getConversionErrors ()
  {
    return m_aConversionErrors;
  }

  /**
   * @return The created XRechnung CII XML (as embedded into the PDF) or <code>null</code> if none
   *         was created.
   */
  public byte @Nullable [] getCIIXML ()
  {
    return m_aCIIXML;
  }

  /**
   * @return The XRechnung validation result of the created CII or <code>null</code> if it was not
   *         validated.
   */
  @Nullable
  public ValidationResultList getCIIResult ()
  {
    return m_aCIIResult;
  }

  /**
   * @return The created ZUGFeRD / Factur-X hybrid PDF or <code>null</code> if none was created. If
   *         not <code>null</code> this may still be invalid - check {@link #isSuccess()}.
   */
  public byte @Nullable [] getPDF ()
  {
    return m_aPDF;
  }

  /**
   * @return <code>true</code> if a PDF was created.
   */
  public boolean hasPDF ()
  {
    return m_aPDF != null;
  }

  /**
   * @return The kaltblut validation result of the created PDF or <code>null</code> if it was not
   *         validated.
   */
  @Nullable
  public HybridValidationResult getHybridResult ()
  {
    return m_aHybridResult;
  }

  /**
   * @return <code>true</code> if the input is valid, the conversion worked without errors, a PDF
   *         was created and (if enabled) the CII and the PDF are valid.
   */
  public boolean isSuccess ()
  {
    return m_sRejectionReason == null &&
           (m_aInputResult == null || m_aInputResult.containsNoError ()) &&
           m_aConversionErrors.containsNoError () &&
           (m_aCIIResult == null || m_aCIIResult.containsNoError ()) &&
           m_aPDF != null &&
           (m_aHybridResult == null || m_aHybridResult.isValid ());
  }
}
