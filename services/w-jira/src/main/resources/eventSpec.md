# 📝 Event Specification

<div style="min-width: 100%; overflow-x: auto; margin: 20px 0;">
  <table style="width: 100%; min-width: 1000px; border-collapse: collapse; text-align: left; font-size: 14px; line-height: 1.6;">
    <thead>
      <tr style="background-color: #f6f8fa; border-bottom: 2px solid #d0d7de;">
        <th style="padding: 12px 16px; font-weight: 600; border: 1px solid #d0d7de; width: 8%; text-align: center;">구분</th>
        <th style="padding: 12px 16px; font-weight: 600; border: 1px solid #d0d7de; width: 22%;">이벤트명 / 설명</th>
        <th style="padding: 12px 16px; font-weight: 600; border: 1px solid #d0d7de; width: 25%;">토픽 (Topic)</th>
        <th style="padding: 12px 16px; font-weight: 600; border: 1px solid #d0d7de; width: 35%;">DTO 상세 ({ key : type })</th>
        <th style="padding: 12px 16px; font-weight: 600; border: 1px solid #d0d7de; width: 10%; text-align: center;">브로커</th>
      </tr>
    </thead>
    <tbody>
      <tr style="border-bottom: 1px solid #d0d7de;">
        <td style="padding: 14px 16px; vertical-align: top; border: 1px solid #d0d7de; text-align: center;"><span style="background-color:#dbedff; color:#0366d6; padding:2px 6px; border-radius:3px; font-size:12px; font-weight:bold;">PUB</span></td>
        <td style="padding: 14px 16px; vertical-align: top; border: 1px solid #d0d7de;"><strong style="color:#0969da;">ProjectChanged</strong><br><span style="color:#57606a; font-size:13px;">프로젝트 생성·정보 변경 (SCR-PRJ-02, SCR-PAD-01)</span></td>
        <td style="padding: 14px 16px; vertical-align: top; font-family: monospace; background-color: #f8f9fa; border: 1px solid #d0d7de; color: #cf222e; font-weight: bold; word-break: break-all;">wini.fct.w-jira.v1.project-changed</td>
        <td style="padding: 14px 16px; vertical-align: top; border: 1px solid #d0d7de; font-size: 13px;">{<br>&emsp;<strong>projectId</strong> : <code>UUID</code><br>&emsp;<strong>projectKey</strong> : <code>String</code><br>&emsp;<strong>changeType</strong> : <code>enum</code> <span style='color:#0969da; font-weight:bold;'>[ CREATED : 생성, UPDATED : 정보 변경 ]</span><br>&emsp;<strong>changedFields</strong> : <code>List[String]</code><br>&emsp;<strong>actorId</strong> : <code>UUID</code><br>&emsp;<strong>occurredAt</strong> : <code>OffsetDateTime</code><br>}<br><br>
          <details style="cursor:pointer;">
            <summary style="color:#0969da; font-weight:bold; margin-bottom:10px;">💡 JSON Payload Example</summary>
            <pre><code class="language-json">
{
    "projectId": "00000000-0000-0000-0000-000000000000",
    "projectKey": "string",
    "changeType": "CREATED",
    "changedFields": null,
    "actorId": "00000000-0000-0000-0000-000000000000",
    "occurredAt": null
}
</code></pre>
          </details>
        </td>
        <td style="padding: 14px 16px; vertical-align: top; text-align: center; border: 1px solid #d0d7de;"><span style="background-color: #dafbe1; color: #1a7f37; padding: 4px 8px; border-radius: 6px; font-size: 12px; font-weight: 600;">kafka</span></td>
      </tr>
      <tr style="border-bottom: 1px solid #d0d7de;">
        <td style="padding: 14px 16px; vertical-align: top; border: 1px solid #d0d7de; text-align: center;"><span style="background-color:#dbedff; color:#0366d6; padding:2px 6px; border-radius:3px; font-size:12px; font-weight:bold;">PUB</span></td>
        <td style="padding: 14px 16px; vertical-align: top; border: 1px solid #d0d7de;"><strong style="color:#0969da;">ProjectMemberChanged</strong><br><span style="color:#57606a; font-size:13px;">프로젝트 멤버 등록·역할 변경·투입 변경·제거 (SCR-PAD-02, SCR-ADM-02 이관)</span></td>
        <td style="padding: 14px 16px; vertical-align: top; font-family: monospace; background-color: #f8f9fa; border: 1px solid #d0d7de; color: #cf222e; font-weight: bold; word-break: break-all;">wini.fct.w-jira.v1.project-member-changed</td>
        <td style="padding: 14px 16px; vertical-align: top; border: 1px solid #d0d7de; font-size: 13px;">{<br>&emsp;<strong>projectId</strong> : <code>UUID</code><br>&emsp;<strong>userId</strong> : <code>UUID</code><br>&emsp;<strong>changeType</strong> : <code>enum</code> <span style='color:#0969da; font-weight:bold;'>[ ADD : 등록, ROLE : 역할 변경, ALLOCATION : 투입 변경, REMOVE : 제거 ]</span><br>&emsp;<strong>role</strong> : <code>String</code><br>&emsp;<strong>actorId</strong> : <code>UUID</code><br>&emsp;<strong>occurredAt</strong> : <code>OffsetDateTime</code><br>}<br><br>
          <details style="cursor:pointer;">
            <summary style="color:#0969da; font-weight:bold; margin-bottom:10px;">💡 JSON Payload Example</summary>
            <pre><code class="language-json">
{
    "projectId": "00000000-0000-0000-0000-000000000000",
    "userId": "00000000-0000-0000-0000-000000000000",
    "changeType": "ADD",
    "role": "string",
    "actorId": "00000000-0000-0000-0000-000000000000",
    "occurredAt": null
}
</code></pre>
          </details>
        </td>
        <td style="padding: 14px 16px; vertical-align: top; text-align: center; border: 1px solid #d0d7de;"><span style="background-color: #dafbe1; color: #1a7f37; padding: 4px 8px; border-radius: 6px; font-size: 12px; font-weight: 600;">kafka</span></td>
      </tr>
      <tr style="border-bottom: 1px solid #d0d7de;">
        <td style="padding: 14px 16px; vertical-align: top; border: 1px solid #d0d7de; text-align: center;"><span style="background-color:#dbedff; color:#0366d6; padding:2px 6px; border-radius:3px; font-size:12px; font-weight:bold;">PUB</span></td>
        <td style="padding: 14px 16px; vertical-align: top; border: 1px solid #d0d7de;"><strong style="color:#0969da;">IssueChanged</strong><br><span style="color:#57606a; font-size:13px;">이슈 생성·필드 수정·상태 전환·삭제 (SCR-ISS-01, SCR-ISS-03, SCR-ISS-04, SCR-AGL-01)</span></td>
        <td style="padding: 14px 16px; vertical-align: top; font-family: monospace; background-color: #f8f9fa; border: 1px solid #d0d7de; color: #cf222e; font-weight: bold; word-break: break-all;">wini.fct.w-jira.v1.issue-changed</td>
        <td style="padding: 14px 16px; vertical-align: top; border: 1px solid #d0d7de; font-size: 13px;">{<br>&emsp;<strong>issueId</strong> : <code>UUID</code><br>&emsp;<strong>issueKey</strong> : <code>String</code><br>&emsp;<strong>projectId</strong> : <code>UUID</code><br>&emsp;<strong>changeType</strong> : <code>enum</code> <span style='color:#0969da; font-weight:bold;'>[ CREATED : 생성, UPDATED : 필드 수정, TRANSITIONED : 상태 전환, DELETED : 삭제 ]</span><br>&emsp;<strong>changedFields</strong> : <code>List[String]</code><br>&emsp;<strong>fromStatusId</strong> : <code>UUID</code><br>&emsp;<strong>toStatusId</strong> : <code>UUID</code><br>&emsp;<strong>statusCategory</strong> : <code>String</code><br>&emsp;<strong>assigneeId</strong> : <code>UUID</code><br>&emsp;<strong>actorId</strong> : <code>UUID</code><br>&emsp;<strong>occurredAt</strong> : <code>OffsetDateTime</code><br>}<br><br>
          <details style="cursor:pointer;">
            <summary style="color:#0969da; font-weight:bold; margin-bottom:10px;">💡 JSON Payload Example</summary>
            <pre><code class="language-json">
{
    "issueId": "00000000-0000-0000-0000-000000000000",
    "issueKey": "string",
    "projectId": "00000000-0000-0000-0000-000000000000",
    "changeType": "CREATED",
    "changedFields": null,
    "fromStatusId": "00000000-0000-0000-0000-000000000000",
    "toStatusId": "00000000-0000-0000-0000-000000000000",
    "statusCategory": "string",
    "assigneeId": "00000000-0000-0000-0000-000000000000",
    "actorId": "00000000-0000-0000-0000-000000000000",
    "occurredAt": null
}
</code></pre>
          </details>
        </td>
        <td style="padding: 14px 16px; vertical-align: top; text-align: center; border: 1px solid #d0d7de;"><span style="background-color: #dafbe1; color: #1a7f37; padding: 4px 8px; border-radius: 6px; font-size: 12px; font-weight: 600;">kafka</span></td>
      </tr>
      <tr style="border-bottom: 1px solid #d0d7de;">
        <td style="padding: 14px 16px; vertical-align: top; border: 1px solid #d0d7de; text-align: center;"><span style="background-color:#dbedff; color:#0366d6; padding:2px 6px; border-radius:3px; font-size:12px; font-weight:bold;">PUB</span></td>
        <td style="padding: 14px 16px; vertical-align: top; border: 1px solid #d0d7de;"><strong style="color:#0969da;">IssueCommentChanged</strong><br><span style="color:#57606a; font-size:13px;">이슈 댓글 작성·수정·삭제 (SCR-ISS-03, SCR-ISS-04 전환 화면 댓글 포함)</span></td>
        <td style="padding: 14px 16px; vertical-align: top; font-family: monospace; background-color: #f8f9fa; border: 1px solid #d0d7de; color: #cf222e; font-weight: bold; word-break: break-all;">wini.fct.w-jira.v1.issue-comment-changed</td>
        <td style="padding: 14px 16px; vertical-align: top; border: 1px solid #d0d7de; font-size: 13px;">{<br>&emsp;<strong>commentId</strong> : <code>UUID</code><br>&emsp;<strong>issueId</strong> : <code>UUID</code><br>&emsp;<strong>issueKey</strong> : <code>String</code><br>&emsp;<strong>projectId</strong> : <code>UUID</code><br>&emsp;<strong>changeType</strong> : <code>enum</code> <span style='color:#0969da; font-weight:bold;'>[ ADDED : 작성, UPDATED : 수정, DELETED : 삭제 ]</span><br>&emsp;<strong>mentionedUserIds</strong> : <code>List[String]</code><br>&emsp;<strong>actorId</strong> : <code>UUID</code><br>&emsp;<strong>occurredAt</strong> : <code>OffsetDateTime</code><br>}<br><br>
          <details style="cursor:pointer;">
            <summary style="color:#0969da; font-weight:bold; margin-bottom:10px;">💡 JSON Payload Example</summary>
            <pre><code class="language-json">
{
    "commentId": "00000000-0000-0000-0000-000000000000",
    "issueId": "00000000-0000-0000-0000-000000000000",
    "issueKey": "string",
    "projectId": "00000000-0000-0000-0000-000000000000",
    "changeType": "ADDED",
    "mentionedUserIds": null,
    "actorId": "00000000-0000-0000-0000-000000000000",
    "occurredAt": null
}
</code></pre>
          </details>
        </td>
        <td style="padding: 14px 16px; vertical-align: top; text-align: center; border: 1px solid #d0d7de;"><span style="background-color: #dafbe1; color: #1a7f37; padding: 4px 8px; border-radius: 6px; font-size: 12px; font-weight: 600;">kafka</span></td>
      </tr>
      <tr style="border-bottom: 1px solid #d0d7de;">
        <td style="padding: 14px 16px; vertical-align: top; border: 1px solid #d0d7de; text-align: center;"><span style="background-color:#dbedff; color:#0366d6; padding:2px 6px; border-radius:3px; font-size:12px; font-weight:bold;">PUB</span></td>
        <td style="padding: 14px 16px; vertical-align: top; border: 1px solid #d0d7de;"><strong style="color:#0969da;">WorkflowChanged</strong><br><span style="color:#57606a; font-size:13px;">워크플로 상태·전환·상태 범주 변경 (SCR-PAD-03). 범주 변경·상태 삭제로 이슈가 바뀌어도 이슈별 이벤트 대신 이 이벤트 1건만 발행 (index C-11)</span></td>
        <td style="padding: 14px 16px; vertical-align: top; font-family: monospace; background-color: #f8f9fa; border: 1px solid #d0d7de; color: #cf222e; font-weight: bold; word-break: break-all;">wini.fct.w-jira.v1.workflow-changed</td>
        <td style="padding: 14px 16px; vertical-align: top; border: 1px solid #d0d7de; font-size: 13px;">{<br>&emsp;<strong>projectId</strong> : <code>UUID</code><br>&emsp;<strong>workflowId</strong> : <code>UUID</code><br>&emsp;<strong>changeType</strong> : <code>enum</code> <span style='color:#0969da; font-weight:bold;'>[ STATUS_ADDED : 상태 추가, STATUS_UPDATED : 상태 수정(이름·범주), STATUS_DELETED : 상태 삭제, TRANSITION_CHANGED : 전환 추가·수정·삭제 ]</span><br>&emsp;<strong>statusId</strong> : <code>UUID</code><br>&emsp;<strong>affectedIssueCount</strong> : <code>Integer</code><br>&emsp;<strong>actorId</strong> : <code>UUID</code><br>&emsp;<strong>occurredAt</strong> : <code>OffsetDateTime</code><br>}<br><br>
          <details style="cursor:pointer;">
            <summary style="color:#0969da; font-weight:bold; margin-bottom:10px;">💡 JSON Payload Example</summary>
            <pre><code class="language-json">
{
    "projectId": "00000000-0000-0000-0000-000000000000",
    "workflowId": "00000000-0000-0000-0000-000000000000",
    "changeType": "STATUS_ADDED",
    "statusId": "00000000-0000-0000-0000-000000000000",
    "affectedIssueCount": 0,
    "actorId": "00000000-0000-0000-0000-000000000000",
    "occurredAt": null
}
</code></pre>
          </details>
        </td>
        <td style="padding: 14px 16px; vertical-align: top; text-align: center; border: 1px solid #d0d7de;"><span style="background-color: #dafbe1; color: #1a7f37; padding: 4px 8px; border-radius: 6px; font-size: 12px; font-weight: 600;">kafka</span></td>
      </tr>
    </tbody>
  </table>
</div>

---
