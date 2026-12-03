import { toVersionDate } from '@/entities/work-version';

export const NOTE_FORMAT = { TEXT: 'TEXT', HTML: 'HTML' };

export const NOTE_FORMAT_LABEL = { TEXT: '텍스트', HTML: 'HTML' };

const INCOMPLETE = ' (미완료)';

const escapeHtml = (value) => String(value ?? '')
  .replace(/&/g, '&amp;')
  .replace(/</g, '&lt;')
  .replace(/>/g, '&gt;')
  .replace(/"/g, '&quot;');

const keyNumber = (issueKey) => Number(String(issueKey).split('-').pop()) || 0;

/**
 * 릴리스 노트(AGL-05 화면 C) - 유형별로 묶고(공통코드 유형 순서) 키 순으로 나열한다.
 * 완료 범주가 아닌 이슈는 includeIncomplete일 때만 넣고 뒤에 "(미완료)"를 붙인다.
 * typeOrder: 유형 코드 배열(공통코드 순서), typeName(code): 유형 이름
 */
export const buildReleaseNote = ({ version, issues, includeIncomplete, format, typeOrder, typeName }) => {
  if (!version) return '';
  const picked = (issues || []).filter((issue) => includeIncomplete || issue.statusCategory === 'DONE');
  const groups = new Map();
  picked.forEach((issue) => {
    if (!groups.has(issue.issueType)) groups.set(issue.issueType, []);
    groups.get(issue.issueType).push(issue);
  });
  const order = (type) => {
    const index = typeOrder.indexOf(type);
    return index < 0 ? Number.MAX_SAFE_INTEGER : index;
  };
  const types = [...groups.keys()].sort((a, b) => order(a) - order(b));
  const date = version.released ? `릴리스 ${toVersionDate(version.releasedAt)}` : `릴리스 예정 ${toVersionDate(version.releaseDate) || '미정'}`;
  const title = `${version.name} 릴리스 노트 (${date})`;
  const line = (issue) => `${issue.issueKey} ${issue.summary}${issue.statusCategory === 'DONE' ? '' : INCOMPLETE}`;
  const sorted = (type) => [...groups.get(type)].sort((a, b) => keyNumber(a.issueKey) - keyNumber(b.issueKey));

  if (format === NOTE_FORMAT.HTML) {
    const sections = types.map((type) => `<h3>${escapeHtml(typeName(type))}</h3>\n<ul>\n${
      sorted(type).map((issue) => `  <li>${escapeHtml(line(issue))}</li>`).join('\n')}\n</ul>`);
    return [`<h2>${escapeHtml(title)}</h2>`, ...sections].join('\n');
  }
  const sections = types.map((type) => [typeName(type), ...sorted(type).map((issue) => `· ${line(issue)}`)].join('\n'));
  return [title, ...sections].join('\n\n');
};
