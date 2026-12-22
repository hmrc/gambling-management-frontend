/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package services

import models.addresslookup.{AddressError, AddressFromLookup, NormalisationResult, NormalisedAddress}
import models.addresslookup.AddressAdjustment.*

import java.text.Normalizer
import scala.util.chaining.*

object AddressNormaliser:

  private val ukCountryCodes          = Set("UK", "GB", "IM", "GG", "JE")
  private val ukTowns                 = Set("Isle of Man", "Guernsey", "Jersey")
  // allowed: a-z A-Z 0-9 space , . / & ' " -   (anything else is removed)
  private val unsupportedChars        = "[^a-zA-Z0-9,./&'\"\\- ]"
  // country must be letters, digits and spaces only
  private val unsupportedCountryChars = "[^a-zA-Z0-9 ]"
  // uk ostcode must be upper case, one space before the last three characters (6-8 characters)
  private val ukPostcode              = "[A-Z]{1,2}[0-9][A-Z0-9]? [0-9][A-Z]{2}".r
  private val countryNameLimit        = 18

  def normalise(raw: AddressFromLookup): Either[AddressError, NormalisationResult] = {
    val isUK = isUkAddress(raw)
    raw
      .pipe(removeUkCountry(isUK, _))
      .pipe(sanitise)
      .pipe(formatUkPostcode(isUK, _))
      .pipe(closeGaps)
      .pipe(repositionNonUkPostcode(isUK, _))
      .pipe(a =>
        val postcodeRemoved = !isUK && a.postcode.isDefined
        val adjustments     = Set(
          Option.when(raw.organisation.isDefined)(OrganisationRemoved),
          Option.when(a.countryName.exists(_.length > countryNameLimit))(CountryTruncated),
          Option.when(postcodeRemoved)(NonUkPostcodeRemoved)
        ).flatten
        toNormalised(truncate(if postcodeRemoved then a.copy(postcode = None) else a))
          .map(NormalisationResult(_, adjustments))
      )
  }

  private def isUkAddress(a: AddressFromLookup): Boolean =
    a.country.exists(code => ukCountryCodes(code.trim)) ||
      List(a.address3, a.address4).flatten.exists(line => ukTowns.exists(_.equalsIgnoreCase(line.trim)))

  private def sanitise(a: AddressFromLookup): AddressFromLookup =
    // S2/S5: accented (Welsh) letters become plain letters before unsupported chars are removed, e.g. ŷ -> y, é -> e
    def clean(s: String, unsupported: String = unsupportedChars): String                    =
      Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").trim.replaceAll(unsupported, "")
    def cleanOpt(o: Option[String], unsupported: String = unsupportedChars): Option[String] =
      o.map(clean(_, unsupported)).filter(_.trim.nonEmpty)

    a.copy(
      address1 = clean(a.address1),
      address2 = cleanOpt(a.address2),
      address3 = cleanOpt(a.address3),
      address4 = cleanOpt(a.address4),
      postcode = cleanOpt(a.postcode),
      countryName = cleanOpt(a.countryName.map(_.replace("(the)", "")), unsupportedCountryChars)
    )

  // lines 1-4 shift up so there are no empty lines in between, so line 1 is only empty when every line is
  private def closeGaps(a: AddressFromLookup): AddressFromLookup =
    val lines = List(Some(a.address1), a.address2, a.address3, a.address4).flatten.filter(_.trim.nonEmpty)
    a.copy(
      address1 = lines.headOption.getOrElse(""),
      address2 = lines.lift(1),
      address3 = lines.lift(2),
      address4 = lines.lift(3)
    )

  // non-UK has no postcode field: use line 4 if it's free
  private def movePostcodeToLine4(a: AddressFromLookup): AddressFromLookup =
    if a.address4.isEmpty then a.copy(address4 = a.postcode, postcode = None) else a

  private def formatUkPostcode(isUK: Boolean, a: AddressFromLookup): AddressFromLookup =
    if isUK then
      a.copy(postcode = a.postcode.map { p =>
        val compact = p.toUpperCase.replaceAll("\\s", "")
        s"${compact.dropRight(3)} ${compact.takeRight(3)}"
      })
    else a

  private def removeUkCountry(isUK: Boolean, a: AddressFromLookup): AddressFromLookup =
    if isUK then a.copy(countryName = None) else a

  private def repositionNonUkPostcode(isUK: Boolean, a: AddressFromLookup): AddressFromLookup =
    if isUK then a else closeGaps(movePostcodeToLine4(a))

  private def truncate(a: AddressFromLookup): AddressFromLookup =
    def cut(s: String, length: Int): String                    = s.trim.take(length).trim
    def cutOpt(o: Option[String], length: Int): Option[String] = o.map(cut(_, length)).filter(_.nonEmpty)

    a.copy(
      address1 = cut(a.address1, 27),
      address2 = cutOpt(a.address2, 27),
      address3 = cutOpt(a.address3, 27),
      address4 = cutOpt(a.address4, 18),
      postcode = cutOpt(a.postcode, 18),
      countryName = cutOpt(a.countryName, countryNameLimit)
    )

  private def toNormalised(a: AddressFromLookup): Either[AddressError, NormalisedAddress] =
    for
      line1 <- Either.cond(a.address1.nonEmpty, a.address1, AddressError.InvalidAddress)
      line2 <- a.address2.filter(_.nonEmpty).toRight(AddressError.InvalidAddress)
      _     <- Either.cond(a.postcode.forall(ukPostcode.matches), (), AddressError.InvalidAddress)
    yield NormalisedAddress(line1, line2, a.address3, a.address4, a.postcode, a.countryName)
