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

import controllers.actions.*
import models.Mode
import models.addresslookup.NormalisedAddress
import models.businessdetails.BusinessAddressSubmission
import models.requests.DataRequest
import pages.addresslookup.{AddressFromLookupPage, NormalisedAddressPage}
import pages.businessdetails.BusinessAddressConfirmationPage
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents, Result}
import repositories.SessionRepository
import services.{AddressNormaliser, GamblingService}
import uk.gov.hmrc.http.HeaderCarrier
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import views.html.addresslookup.CheckFormattingInterrupterView

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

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
      val missingDataRedirect =
        Future.successful(Redirect(controllers.agent.routes.ManageYourDetailsController.onPageLoad()))

      request.userAnswers
        .get(AddressFromLookupPage)
        .fold(missingDataRedirect)(rawAddress =>
          AddressNormaliser.normalise(rawAddress) match {
            case Left(_)                                      =>
              // TODO redirect to Error Page https://confluence.tools.tax.service.gov.uk/spaces/RBD/pages/1446249580/ERR-ADLK+-+Address+error
              Future.successful(Redirect(controllers.businessdetails.routes.RemoveEmailAddressController.onPageLoad()))
            case Right(result) if result.adjustments.nonEmpty =>
              for {
                updatedAnswers <- Future.fromTry(request.userAnswers.set(NormalisedAddressPage, result.address))
                _              <- sessionRepository.set(updatedAnswers)
              } yield Ok(view(result.address, mode))
            case Right(result)                                => submitToChrisAndRedirect(result.address)
          }
        )
    }

  def onSubmit(mode: Mode): Action[AnyContent] =
    (agentOnly andThen getData andThen requireData andThen requireBusinessDetails).async { implicit request =>
      val missingDataRedirect =
        Future.successful(Redirect(controllers.agent.routes.ManageYourDetailsController.onPageLoad()))
      request.userAnswers.get(NormalisedAddressPage).fold(missingDataRedirect)(submitToChrisAndRedirect)
    }

  private def submitToChrisAndRedirect(
    address: NormalisedAddress
  )(using request: DataRequest[AnyContent], hc: HeaderCarrier): Future[Result] =
    val submission = BusinessAddressSubmission(
      addressLine1 = address.address1,
      addressLine2 = address.address2.getOrElse(""),
      addressLine3 = address.address3,
      addressLine4 = address.address4,
      postcode = address.postcode,
      country = address.countryName,
      submitterEmail = None
    )

    for {
      submissionResponse <- gamblingService.updateBusinessAddress(submission)
      updatedAnswers     <- Future.fromTry(request.userAnswers.set(BusinessAddressConfirmationPage, submissionResponse))
      withoutRaw         <- Future.fromTry(updatedAnswers.remove(AddressFromLookupPage))
      clearedAnswers     <- Future.fromTry(withoutRaw.remove(NormalisedAddressPage))
      _                  <- sessionRepository.set(clearedAnswers)
    } yield Redirect(controllers.businessdetails.routes.ChangeBusinessAddressConfirmationController.onPageLoad())
}
