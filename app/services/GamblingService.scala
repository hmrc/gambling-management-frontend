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

import connectors.GamblingConnector
import models.{GamblingError, MgdCertificate, ReturnSummary, ReturnSummaryError}
import models.agent.{AgentDetails, ClientListStatus}
import models.businessdetails.{BusinessAddressSubmission, BusinessNameSubmission, ChrisSubmissionResponse}
import uk.gov.hmrc.http.{HeaderCarrier, UpstreamErrorResponse}

import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

@Singleton
class GamblingService @Inject() (
  connector: GamblingConnector
)(using ExecutionContext):

  def retrieveCertificate(mgdRegNumber: String)(implicit hc: HeaderCarrier): Future[MgdCertificate] =
    connector.getCertificate(mgdRegNumber)

  def getReturnSummary(
    mgdRegNumber: String
  )(using hc: HeaderCarrier): Future[Either[ReturnSummaryError, ReturnSummary]] =
    connector.getReturnSummary(mgdRegNumber)

  def startClientListRetrieval(using HeaderCarrier): Future[ClientListStatus] =
    connector.startClientList.map(_.result)

  def getClientListStatus(using HeaderCarrier): Future[ClientListStatus] =
    connector.getClientListStatus.map(_.result)

  def getAgentDetails(using HeaderCarrier): Future[Either[GamblingError, AgentDetails]] =
    connector.getAgentDetails

  def hasClient(regime: String, regNumber: String)(using HeaderCarrier): Future[Boolean] =
    connector.hasClient(regime, regNumber).map(_.hasClient)

  def updateBusinessName(request: BusinessNameSubmission)(using HeaderCarrier): Future[ChrisSubmissionResponse] =
    connector.updateBusinessName(request)

  def updateBusinessAddress(request: BusinessAddressSubmission)(using HeaderCarrier): Future[ChrisSubmissionResponse] =
    connector.updateBusinessAddress(request)
