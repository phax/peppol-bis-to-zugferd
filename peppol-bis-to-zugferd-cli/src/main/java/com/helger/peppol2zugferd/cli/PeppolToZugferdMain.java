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
package com.helger.peppol2zugferd.cli;

import java.io.File;
import java.nio.file.Files;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;

import org.jspecify.annotations.NonNull;

import com.helger.diagnostics.error.IError;
import com.helger.io.file.FilenameHelper;
import com.helger.kaltblut.core.model.EZugferdCountry;
import com.helger.kaltblut.core.validate.HybridFinding;
import com.helger.peppol2zugferd.PeppolToZugferdConverter;
import com.helger.peppol2zugferd.PeppolToZugferdResult;
import com.helger.peppol2zugferd.PeppolToZugferdSettings;

import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

/**
 * Command-line client to convert Peppol BIS Billing 3 UBL invoices to ZUGFeRD / Factur-X hybrid
 * invoices with the profile XRECHNUNG.
 *
 * @author Philip Helger
 */
@Command (name = "peppol-bis-to-zugferd",
          mixinStandardHelpOptions = true,
          description = "Converts Peppol BIS Billing 3 UBL invoices and credit notes to ZUGFeRD / Factur-X hybrid invoices (PDF/A-3) " +
                        "with the profile XRECHNUNG.",
          separator = " ")
public final class PeppolToZugferdMain implements Callable <Integer>
{
  @Parameters (arity = "1..*", paramLabel = "XML", description = "The Peppol BIS Billing 3 UBL files to convert")
  private List <File> m_aFiles;

  @Option (names = { "-o", "--output-dir" },
           paramLabel = "dir",
           description = "Directory for the PDF files. Default is the directory of the respective XML.")
  private File m_aOutputDir;

  @Option (names = "--xrechnung-version",
           paramLabel = "version",
           description = "XRechnung version of the created CII. Default is ${DEFAULT-VALUE}.")
  private String m_sXRechnungVersion = PeppolToZugferdSettings.DEFAULT_XRECHNUNG_VERSION;

  @Option (names = "--buyer-reference",
           paramLabel = "ref",
           description = "Buyer reference (BT-10, e.g. the Leitweg-ID) to use if the invoice has none. Required by XRechnung.")
  private String m_sBuyerReference;

  @Option (names = "--no-embed-attachments",
           description = "Do not embed the attachments of the invoice (BG-24) as separate files into the PDF")
  private boolean m_bNoEmbedAttachments;

  @Option (names = { "-c", "--country" },
           description = "Country-specific carrier rules of kaltblut for the created PDF. Default is ${DEFAULT-VALUE}. Values: ${COMPLETION-CANDIDATES}")
  private EZugferdCountry m_eCountry = EZugferdCountry.DE;

  @Option (names = "--no-pdfa", description = "Skip the PDF/A-3 validation of the created PDF")
  private boolean m_bNoPdfA;

  @Option (names = "--no-input-validation", description = "Skip the Peppol BIS Billing 3 validation of the input")
  private boolean m_bNoInputValidation;

  @Option (names = "--no-result-validation",
           description = "Skip the validation of the result (CII against XRechnung, PDF with kaltblut)")
  private boolean m_bNoResultValidation;

  @Option (names = "--force-output", description = "Write the PDF even if a validation reports errors")
  private boolean m_bForceOutput;

  private boolean _convert (@NonNull final File aFile)
  {
    System.out.println ("File: " + aFile.getName ());
    try
    {
      final PeppolToZugferdSettings aSettings = new PeppolToZugferdSettings ();
      aSettings.setXRechnungVersion (m_sXRechnungVersion)
               .setDefaultBuyerReference (m_sBuyerReference)
               .setEmbedAttachments (!m_bNoEmbedAttachments)
               .setCountry (m_eCountry)
               .setCheckPdfA3 (!m_bNoPdfA)
               .setValidateInput (!m_bNoInputValidation)
               .setValidateResult (!m_bNoResultValidation);

      final PeppolToZugferdResult aResult = new PeppolToZugferdConverter (aSettings).convert (Files.readAllBytes (aFile.toPath ()));

      if (aResult.getRejectionReason () != null)
        System.out.println ("  [REJECTED] " + aResult.getRejectionReason ());
      if (aResult.getInputResult () != null)
        aResult.getInputResult ().forEachFlattened (x -> System.out.println ("  [PEPPOL] " + x.getAsString (Locale.ROOT)));
      for (final IError aError : aResult.getConversionErrors ())
        System.out.println ("  [CONVERT] " + aError.getAsString (Locale.ROOT));
      if (aResult.getCIIResult () != null)
        aResult.getCIIResult ().forEachFlattened (x -> System.out.println ("  [XRECHNUNG] " + x.getAsString (Locale.ROOT)));
      if (aResult.getHybridResult () != null)
        for (final HybridFinding aFinding : aResult.getHybridResult ().getAllFindings ())
          System.out.println ("  [PDF] " + aFinding);

      if (aResult.hasPDF () && (aResult.isSuccess () || m_bForceOutput))
      {
        final File aDir = m_aOutputDir != null ? m_aOutputDir : aFile.getAbsoluteFile ().getParentFile ();
        final File aDestFile = new File (aDir, FilenameHelper.getBaseName (aFile.getName ()) + ".pdf");
        Files.createDirectories (aDir.toPath ());
        Files.write (aDestFile.toPath (), aResult.getPDF ());
        System.out.println ("  Wrote " + aDestFile.getPath ());
      }
      System.out.println ("  => " + (aResult.isSuccess () ? "OK" : "FAILED"));
      return aResult.isSuccess ();
    }
    catch (final Exception ex)
    {
      System.err.println ("  Failed to convert '" + aFile.getPath () + "': " + ex.getMessage ());
      return false;
    }
  }

  /**
   * Convert all files.
   *
   * @return 0 if all files were converted successfully, 1 otherwise.
   */
  public Integer call ()
  {
    int nFailed = 0;
    for (final File aFile : m_aFiles)
      if (!_convert (aFile))
        nFailed++;
    return Integer.valueOf (nFailed == 0 ? 0 : 1);
  }

  /**
   * Main entry point.
   *
   * @param aArgs
   *        The command line arguments.
   */
  public static void main (final String [] aArgs)
  {
    final CommandLine aCmd = new CommandLine (new PeppolToZugferdMain ());
    aCmd.setCaseInsensitiveEnumValuesAllowed (true);
    System.exit (aCmd.execute (aArgs));
  }
}
