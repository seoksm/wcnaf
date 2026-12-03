/**
 * entities/work-component Public API - wini-work 구성요소 (w-jira, SCR-PAD-05)
 */
export { fetchComponents } from './api/workComponentApi';
export {
  COMPONENT_DEFAULT_ASSIGNEE,
  COMPONENT_DEFAULT_ASSIGNEE_LABEL,
  COMPONENT_NAME_MAX,
  COMPONENT_DESCRIPTION_MAX,
  COMPONENTS_PER_ISSUE_MAX,
} from './model/constants';
