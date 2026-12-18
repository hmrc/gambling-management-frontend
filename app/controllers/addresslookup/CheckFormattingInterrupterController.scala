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

package controllers.addresslookup

import connectors.GamblingConnector
import controllers.actions.*
import controllers.routes
import models.addresslookup.AddressFromLookup
import models.agent.ContactNumbers
import models.businessdetails.{BusinessAddressSubmission, BusinessContactDetailSubmission}
import models.requests.DataRequest
import models.{BusinessDetails, Mode}
import pages.addresslookup.AddressFromLookupPage
import pages.businessdetails.*
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents, RequestHeader}
import repositories.SessionRepository
import services.GamblingService
import uk.gov.hmrc.http.HeaderCarrier
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import viewmodels.businessContact.{BusinessContactHelpers, ContactNumbersSummary, EmailAddressSummary, FaxNumberSummary}
import viewmodels.govuk.summarylist.*
import views.html.addresslookup.CheckFormattingInterrupterView

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}
import scala.util.Try

class CheckFormattingInterrupterController @Inject() (
  override val messagesApi: MessagesApi,
  sessionRepository: SessionRepository,
  agentOnly: AgentOnlyAction,
  getData: DataRetrievalAction,
  requireData: DataRequiredAction,
  requireBusinessDetails: BusinessDetailsRequiredAction,
  gamblingService: GamblingService,
  val controllerComponents: MessagesControllerComponents,
  view: CheckFormattingInterrupterView
)(implicit ec: ExecutionContext)
    extends FrontendBaseController
    with I18nSupport {

  def onPageLoad(mode: Mode): Action[AnyContent] =
    (agentOnly andThen getData andThen requireData andThen requireBusinessDetails).async { implicit request =>
      request.userAnswers.get(AddressFromLookupPage) match {
        case Some(address) =>
//          logAddress(address, "BEFORE")
          val (finalAddress, triggerADLKP_M1, triggerADLKP_T4, triggerERR_ADLK_S4, triggerADLK_M5) = (for {
            (addressStage1, triggerADLKP_M1) <- Try(removeOrganisation(address))
            (addressStage2, isUk)            <- Try(removeCountryForUK(addressStage1))
            addressStage3                    <- Try(sanitise(addressStage2))
            addressStage4                    <- Try(moveLinesFirstPass(addressStage3))
            addressStage5                    <- if (!isUk) Try(movePostcodeForNonUK(addressStage4)) else Try(addressStage4)
            (addressStage6, triggerADLKP_T4) <- Try(truncate(addressStage5))
            triggerADLK_M5                   <- if (!isUk) Try(doesNonUkHavePostcode(addressStage6)) else Try(false)
            triggerERR_ADLK_S4               <- Try(!isAddressValid(addressStage6))
          } yield (addressStage6, triggerADLKP_M1, triggerADLKP_T4, triggerERR_ADLK_S4, triggerADLK_M5)).get
//          logAddress(finalAddress, "AFTER")
          println(
            s"JBS triggerADLKP_M1=$triggerADLKP_M1  triggerADLKP_T4=$triggerADLKP_T4  triggerADLK_M5=$triggerADLK_M5  triggerERR_ADLK_S4=$triggerERR_ADLK_S4"
          )

          if (triggerERR_ADLK_S4) {
            // TODO redirect to Error Page https://confluence.tools.tax.service.gov.uk/spaces/RBD/pages/1446249580/ERR-ADLK+-+Address+error
            Future.successful(
              Redirect(controllers.businessdetails.routes.RemoveEmailAddressController.onPageLoad())
            )
          } else if (triggerADLKP_M1 || triggerADLKP_T4 || triggerADLK_M5) {
            for {
              userAnswersWithAddress <- Future.fromTry(request.userAnswers.set(AddressFromLookupPage, finalAddress))
              _                      <- sessionRepository.set(userAnswersWithAddress)
            } yield Ok(view(finalAddress, mode))
          } else {
            println(s"JBS CALLING 1 submitToChrisAndRedirect ")
            submitToChrisAndRedirect(finalAddress)
          }

        case None =>
          Future.successful(
            Redirect(
              controllers.agent.routes.ManageYourDetailsController.onPageLoad()
            ) // TODO where to go if mongo empty?
          )
      }
    }

  def onSubmit(mode: Mode): Action[AnyContent] =
    (agentOnly andThen getData andThen requireData andThen requireBusinessDetails).async { implicit request =>
      request.userAnswers.get(AddressFromLookupPage) match {
        case Some(address) =>
          println(s"JBS CALLING 2 submitToChrisAndRedirect ")
          submitToChrisAndRedirect(address)
        case None          =>
          // TODO where to go if mongo empty?
          Future.successful(Redirect(controllers.agent.routes.ManageYourDetailsController.onPageLoad()))
      }
    }

  private def submitToChrisAndRedirect(
    addr: AddressFromLookup
  )(using request: DataRequest[AnyContent], hc: HeaderCarrier) =
    // TODO  submit to CHris (DTR-10597) and then Redirect to BD-BA-CNF - Change business address confirmation  DTR-10190
    val submission = BusinessAddressSubmission(
      addressLine1 = addr.address1,
      addressLine2 = addr.address2.getOrElse(""),
      addressLine3 = addr.address3,
      addressLine4 = addr.address4,
      postcode = addr.postcode,
      country = addr.countryName,
      submitterEmail = None
    )

    for {
      _ <- Future.successful(println("BEFORE updateBusinessAddress"))
      submissionResponse <- gamblingService.updateBusinessAddress(submission)
      _ <- Future.successful(println("AFTER updateBusinessAddress : " + submissionResponse))
      updatedAnswers     <- Future.fromTry(request.userAnswers.set(BusinessAddressConfirmationPage, submissionResponse))
      // TODO new PAGE BusinessAddressConfirmationPage
      clearedAnswers     <- Future.fromTry(updatedAnswers.remove(AddressFromLookupPage))
      _                  <- sessionRepository.set(clearedAnswers)
    } yield {
      Redirect(controllers.businessdetails.routes.CheckBusinessDetailsController.onPageLoad())
    } // TODO redirect to BD-BA-CNF

  private def removeOrganisation(address: AddressFromLookup): (AddressFromLookup, Boolean) =
    // ADLK sometimes returns an Organisation Name and we have to remove it and alert the user
    address.organisation match
      case Some(_) => (address.copy(organisation = None), true)
      case None    => (address, false)

  private def removeCountryForUK(address: AddressFromLookup): (AddressFromLookup, Boolean) = {
    val isleOfMan            = "Isle of Man"
    val ukCodes: Seq[String] = List("UK", "GB", "IM", "GG", "JE")

    address.country match {
      case Some(code) if ukCodes.contains(code.trim) =>
        (address.copy(country = None, countryName = None), true)
      case _                                         =>
        address.address3 match {
          case Some(address3) if address3.trim.contains(isleOfMan) =>
            (address.copy(country = None, countryName = None), true)
          case _                                                   =>
            address.address4 match {
              case Some(address4) if address4.trim.contains(isleOfMan) =>
                (address.copy(country = None, countryName = None), true)
              case _                                                   =>
                (address, false)
            }
        }
    }
  }

  private def sanitise(address: AddressFromLookup): AddressFromLookup = {
    def doReplaceCountry(op: Option[String]): Option[String] = op match
      // TODO this should probably be for all lines, but need to confirm with Ashitosh on what chars are allowed in DB and the AS-IS
      case Some(line) =>
        val lineWithWelshMappings = line
          .replace("â", "a")
          .replace("ê", "e")
          .replace("î", "i")
          .replace("ô", "o")
          .replace("û", "u")
          .replace("ŵ", "w")
          .replace("ŷ", "y")
        Option(doReplace(lineWithWelshMappings.replace("(the)", ""))).filter(_.trim.nonEmpty)
      case None       => None

    def doReplaceOption(op: Option[String]) = op match
      case Some(line) => Option(doReplace(line)).filter(_.trim.nonEmpty)
      case _          => None

    def doReplace(str: String) = {
      val regEx            = "[@#$%*+=?!~;:<>`_\\(\\){}\\[\\]]"
      val regExIncludeOnly = "[^a-zA-Z0-9,./&'\"\\\\\\- ]"
      str.trim.replaceAll(regExIncludeOnly, "")
    }

    address.copy(
      address1 = doReplace(address.address1),
      address2 = doReplaceOption(address.address2),
      address3 = doReplaceOption(address.address3),
      address4 = doReplaceOption(address.address4),
      postcode = doReplaceOption(address.postcode),
      countryName = doReplaceCountry(address.countryName)
    )
  }

  private def truncate(address: AddressFromLookup): (AddressFromLookup, Boolean) = {
    def doTruncateCountry(op: Option[String], length: Int): (Option[String], Boolean) = op match
      case Some(line) => (Option(truncate(line, length)).filter(_.trim.nonEmpty), line.length > length)
      case None       => (None, false)

    def doTruncateOption(op: Option[String], length: Int) = op match
      case Some(line) => Option(truncate(line, length)).filter(_.trim.nonEmpty)
      case _          => None

    def truncate(str: String, length: Int) =
      str.trim.take(length)

    val (newCountry, triggerADLKP) = doTruncateCountry(address.countryName, 18)
    (
      address.copy(
        address1 = truncate(address.address1, 27),
        address2 = doTruncateOption(address.address2, 27),
        address3 = doTruncateOption(address.address3, 27),
        address4 = doTruncateOption(address.address4, 18),
        postcode = doTruncateOption(address.postcode, 18),
        countryName = newCountry
      ),
      triggerADLKP
    )
  }

  private def movePostcodeTo4(a: AddressFromLookup) = lineIsEmpty(a.address4) match
    case true  => a.copy(address4 = a.postcode, postcode = None)
    case false => a

  private def moveLine4to3(a: AddressFromLookup) = lineIsEmpty(a.address3) match
    case true  => a.copy(address3 = a.address4, address4 = None)
    case false => a

  private def moveLine3to2(a: AddressFromLookup) = lineIsEmpty(a.address2) match
    case true  => a.copy(address2 = a.address3, address3 = None)
    case false => a

  private def moveLinesFirstPass(address: AddressFromLookup): AddressFromLookup =
    // UK address has [Line1, Line2, Line3, Line4, Postcode]
    moveLine4to3(moveLine3to2(moveLine4to3(address)))

  private def movePostcodeForNonUK(address: AddressFromLookup): AddressFromLookup =
    // Non-UK address has [Line1, Line2, Line3, Line4, Country] BUT Postcode is provided by ADLK
    moveLine3to2(moveLine4to3(movePostcodeTo4(address)))

  private def lineIsEmpty(op: Option[String]): Boolean =
    !op.exists(_.trim.nonEmpty)

  private def isAddressValid(address: AddressFromLookup): Boolean =
    address.address1 match
      case line1 if line1.trim.nonEmpty => true
      case _                            =>
        address.address2 match {
          case Some(_) => true
          case None    => false
        }

  private def doesNonUkHavePostcode(address: AddressFromLookup): Boolean =
    address.postcode match
      case Some(_) => true
      case _       => false

  def logAddress(address: AddressFromLookup, txt: String) =
    println(s"$txt add1 =${address.organisation.getOrElse("None")}<<<")
    println(s"$txt add1 =${address.organisation.getOrElse("").length}")
    println(s"$txt add1 =${address.address1}<<<")
    println(s"$txt add1 =${address.address1.length}")
    println(s"$txt add2 =${address.address2.getOrElse("None")}<<<")
    println(s"$txt add2 =${address.address2.getOrElse("").length}")
    println(s"$txt add3 =${address.address3.getOrElse(None)}<<<")
    println(s"$txt add3 =${address.address3.getOrElse("").length}")
    println(s"$txt add4 =${address.address4.getOrElse("None")}<<<")
    println(s"$txt add4 =${address.address4.getOrElse("").length}")
    println(s"$txt postcode =${address.postcode.getOrElse("None")}<<<")
    println(s"$txt postcode =${address.postcode.getOrElse("").length}")
    println(s"$txt country =${address.country.getOrElse("None")}<<<")
    println(s"$txt country =${address.country.getOrElse("").length}")
    println(s"$txt country =${address.countryName.getOrElse("None")}<<<")
    println(s"$txt country =${address.countryName.getOrElse("").length}")
}
