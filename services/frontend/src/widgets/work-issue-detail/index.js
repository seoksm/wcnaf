/**
 * widgets/work-issue-detail Public API - SCR-ISS-03 이슈 상세 조합(상세 + 전환 + 하위 이슈 추가)
 * 이슈 목록·이슈 보드·내 이슈(다이얼로그)와 단독 라우트 /issue/:issueKey가 같은 조합을 쓴다.
 */
export { useIssueDetailHost } from './model/useIssueDetailHost';
export { IssueDetailContent } from './ui/IssueDetailContent';
export { IssueDetailDialog } from './ui/IssueDetailDialog';
