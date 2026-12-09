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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.Document;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.string.StringHelper;
import com.helger.ddd.DocumentDetails;
import com.helger.ddd.DocumentDetailsDeterminator;
import com.helger.ddd.model.DDDSyntaxList;
import com.helger.ddd.model.DDDValueProviderList;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.phive.api.execute.ValidationExecutionManager;
import com.helger.phive.api.executorset.IValidationExecutorSet;
import com.helger.phive.api.executorset.ValidationExecutorSetRegistry;
import com.helger.phive.api.result.ValidationResultList;
import com.helger.phive.api.validity.IValidityDeterminator;
import com.helger.phive.en16931.EN16931Validation;
import com.helger.phive.xml.source.IValidationSourceXML;
import com.helger.phive.xml.source.ValidationSourceXML;
import com.helger.phive.xrechnung.XRechnungValidation;

/**
 * Validates the created XRechnung CII D16B invoice. The validation rules are determined by DDD from
 * the Customization ID (BT-24) of the CII, so that a different XRechnung version automatically uses
 * the matching rules (via phive-rules-xrechnung).
 *
 * @author Philip Helger
 */
@Immutable
public final class XRechnungCIIValidator
{
  private static final Logger LOGGER = LoggerFactory.getLogger (XRechnungCIIValidator.class);

  private static final ValidationExecutorSetRegistry <IValidationSourceXML> REGISTRY = new ValidationExecutorSetRegistry <> ();
  static
  {
    // The EN 16931 rules are a prerequisite of the XRechnung rules
    EN16931Validation.initEN16931 (REGISTRY);
    XRechnungValidation.initXRechnung (REGISTRY);
  }

  private XRechnungCIIValidator ()
  {}

  /**
   * Get the validation rules to use for the provided CII.
   *
   * @param aCIIDoc
   *        The CII D16B DOM document. May not be <code>null</code>.
   * @return <code>null</code> if no matching validation rules are available.
   */
  @Nullable
  public static IValidationExecutorSet <IValidationSourceXML> getValidationExecutorSet (@NonNull final Document aCIIDoc)
  {
    ValueEnforcer.notNull (aCIIDoc, "CIIDoc");

    final DocumentDetails aDD = new DocumentDetailsDeterminator (DDDSyntaxList.getDefaultSyntaxList (),
                                                                 DDDValueProviderList.getDefaultValueProviderList ()).findDocumentDetails (aCIIDoc.getDocumentElement ());
    if (aDD == null || StringHelper.isEmpty (aDD.getVESID ()))
      return null;
    final DVRCoordinate aVESID = DVRCoordinate.parseOrNull (aDD.getVESID ());
    return aVESID == null ? null : REGISTRY.getOfID (aVESID);
  }

  /**
   * Validate the provided CII.
   *
   * @param aVES
   *        The validation rules to use, as returned by
   *        {@link #getValidationExecutorSet(Document)}. May not be <code>null</code>.
   * @param aCIIDoc
   *        The CII D16B DOM document. May not be <code>null</code>.
   * @return The validation result list. Never <code>null</code>.
   */
  @NonNull
  public static ValidationResultList validate (@NonNull final IValidationExecutorSet <IValidationSourceXML> aVES,
                                               @NonNull final Document aCIIDoc)
  {
    ValueEnforcer.notNull (aVES, "VES");
    ValueEnforcer.notNull (aCIIDoc, "CIIDoc");

    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("Validating against " + aVES.getDisplayName ());

    return ValidationExecutionManager.executeValidation (IValidityDeterminator.createDefault (),
                                                         aVES,
                                                         ValidationSourceXML.create ("cii.xml", aCIIDoc));
  }
}
