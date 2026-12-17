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
import models.Mode
import models.addresslookup.AddressFromLookup
import models.agent.ContactNumbers
import models.businessdetails.BusinessContactDetailSubmission
import pages.addresslookup.AddressFromLookupPage
import pages.businessdetails.{BusinessContactDetailConfirmationPage, ChangeContactNumbersPage, ChangeEmailAddressPage, ChangeFaxNumberPage}
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import repositories.SessionRepository
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import viewmodels.businessContact.{BusinessContactHelpers, ContactNumbersSummary, EmailAddressSummary, FaxNumberSummary}
import viewmodels.govuk.summarylist.*
import views.html.addresslookup.CheckFormattingInterrupterView

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class CheckFormattingInterrupterController @Inject() (
  override val messagesApi: MessagesApi,
  sessionRepository: SessionRepository,
  agentOnly: AgentOnlyAction,
  getData: DataRetrievalAction,
  requireData: DataRequiredAction,
//  gamblingConnector: GamblingConnector,
  val controllerComponents: MessagesControllerComponents,
  view: CheckFormattingInterrupterView
)(implicit ec: ExecutionContext)
    extends FrontendBaseController
    with I18nSupport {

  def onPageLoad(mode: Mode): Action[AnyContent] =
    (agentOnly andThen getData andThen requireData).async { implicit request =>
      request.userAnswers.get(AddressFromLookupPage) match {

        case Some(address) =>

          println(s"add1 =${address.address1}<<<")
          println(s"add1 =${address.address1.length}")
          println(s"add2 =${address.address2.getOrElse("")}<<<")
          println(s"add2 =${address.address2.getOrElse("").length}")
          println(s"add3 =${address.address3.getOrElse("")}<<<")
          println(s"add3 =${address.address3.getOrElse("").length}")
          println(s"add4 =${address.address4.getOrElse("")}<<<")
          println(s"add4 =${address.address4.getOrElse("").length}")
          println(s"postcode =${address.postcode.getOrElse("")}<<<")
          println(s"postcode =${address.postcode.getOrElse("").length}")
          println(s"country =${address.country.getOrElse("")}<<<")
          println(s"country =${address.country.getOrElse("").length}")
          println(s"fullAddress =${address.fullAddress}")
          // BusinessDetailsPage doesnt need updating as CheckBusinessDetailsController loads bd everytime, and BusinessDetailsPage is never read
          // TODO : OUT OF SCOPE - compare FULL agent address from Page object with ADLK-address??? check they actaully changed something???
          // READ THIS : https://confluence.tools.tax.service.gov.uk/spaces/RBD/pages/1456275656/Agent+Address+Lookup+incompatibilities%C2%A0

          // My Notes :  (so probably dont make sense :)
          // discard ORG Name
          // if line 2,3,4 empty, then postcode moved up, otherwise postcode deleted and SHOW TRIMMMED PAGE
          // countries with brackets = sanatise and dont tell ??  ONLY CODE IS RETURNED / STORED
          // country size = 27 , but 30 on DB - ONLY APX 2 chars IS RETURNED AS CODE - do we map it to description
          // does ORG show on select+confirm page even when flag is false? = Yes for confirm, Not sure about SelectPage

          val add1                          = removeCountryForGB_IM_GG_JY_Codes(address)
          val sanitisedAddress              = sanitiseAddress(add1)
          val add3                          = removeSpecialCharactersInCountryNames(sanitisedAddress)
          val (truncatedAddress, changed_1) = formatAddress(add3)
          val (formattedAddress, changed_2) = formatAddress(truncatedAddress)
//          val (formattedAddress, changed_3) = formatAddress(truncatedAddress)  TODO: each special reformat M2 M4 M5
//          val (formattedAddress, changed_4) = formatAddress(truncatedAddress)
//          val (formattedAddress, changed_5) = formatAddress(truncatedAddress)

          for {

            // TODO ONLY DO THIS IF change1 || changed 2 - OR MAYBE EASIER TO JUST WRITE IT EVERYTIME, otherwise need to add changedFlag to removeCountryForGB_IM_GG_JY_Codes, etc
            userAnswersWithAddress <- Future.fromTry(request.userAnswers.set(AddressFromLookupPage, formattedAddress))
            _                      <- sessionRepository.set(userAnswersWithAddress)
          } yield
            if changed_1 || changed_2 then Ok(view(formattedAddress, mode)) // display CheckFormattingInterrupterView
            else
              // TODO   ELSE IF submit to CHris (DTR-10597) and then Redirect to BD-BA-CNF - Change business address confirmation  DTR-10190
              Redirect(
                controllers.businessdetails.routes.CheckBusinessDetailsController.onPageLoad()
              ) // TODO Redirect to BD-BA-CNF

        case None => Future.successful(Redirect(controllers.agent.routes.ManageYourDetailsController.onPageLoad()))
      }
    }

  def onSubmit(mode: Mode): Action[AnyContent] =
    (agentOnly andThen getData andThen requireData) { implicit request =>
      request.userAnswers.get(AddressFromLookupPage) match {

        case Some(address) =>

          // TODO: submit to CHris (DTR-10597) and then Redirect to BD-BA-CNF - Change business address confirmation  DTR-10190
          Redirect(controllers.businessdetails.routes.CheckBusinessDetailsController.onPageLoad()) // TODO

        case None =>
          Redirect(
            controllers.agent.routes.ManageYourDetailsController.onPageLoad()
          )
      }
    }

  def removeCountryForGB_IM_GG_JY_Codes(address: AddressFromLookup): AddressFromLookup =
    // TODO
    address

  def sanitiseAddress(address: AddressFromLookup): AddressFromLookup =
    // TODO sanitise each line of address
    address

  def removeSpecialCharactersInCountryNames(address: AddressFromLookup): AddressFromLookup =
    // TODO
    address

  def truncateAddressAll6Lines(address: AddressFromLookup): (AddressFromLookup, Boolean) = {
    val changed = false
    // TODO truncate each line of address, and create "changed" flag TRUE if any changes were made
    (address, changed)
  }

  def formatAddress(address: AddressFromLookup): (AddressFromLookup, Boolean) = {
    val changed = false
    // TODO format each line of address, and create "changed" flag TRUE if any changes were made
    (address, changed)
  }

  def sanitise(str: String): String =
    // REPLACE ALL   @#$%*+=?!~;:<>_`(){}[]  WITH EMPTY CHAR
    //   use this to test it  val strrr = "abc1@2#3$4*5(6)7{8}9[10]11<12\\13/14;15:16`17_18~"   println(s"sanitise =${sanitise(strrr)}")
    str.replaceAll("[@#$%*+=?!~;:<>`_\\(\\)\\{\\}\\[\\]]", "")

//  private def isIomOrCiAddress(address: AddressFromLookup): Boolean =
//    // TODO: maybe move this to Chris submission class function if it's needed
//    // Remove country when GB, IM, GG and JY country codes are used
//    // or create new function to check country code
//    address.postcode.exists { postcode =>
//      val normalised = postcode.trim.toUpperCase
//
//      normalised.startsWith("IM") ||
//      normalised.startsWith("JE") ||
//      normalised.startsWith("GY")
//    }

}
