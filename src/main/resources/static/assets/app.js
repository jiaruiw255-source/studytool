const state = { courses: [], activeCourse: null, contextCourse: null, editingCourseId: null, activeStudySet: null, studyIndex: 0, answerRevealed: false, toastTimer: null };
const $ = (selector) => document.querySelector(selector);

async function api(path, options = {}) {
  const request = { ...options };
  if (request.method && !['GET', 'HEAD', 'OPTIONS'].includes(request.method.toUpperCase())) {
    const token = document.cookie.split('; ').find((part) => part.startsWith('XSRF-TOKEN='))?.slice('XSRF-TOKEN='.length);
    if (token) { request.headers = new Headers(request.headers || {}); request.headers.set('X-XSRF-TOKEN', decodeURIComponent(token)); }
  }
  const response = await fetch(path, request);
  if (!response.ok) {
    let message = `Request failed (${response.status})`;
    try { const body = await response.json(); message = body.detail || body.message || body.error || message; } catch { }
    throw new Error(message);
  }
  if (response.status === 204) return null;
  return response.json();
}

function notify(message, error = false) {
  const toast = $('#toast');
  toast.textContent = message;
  toast.classList.toggle('error', error);
  toast.classList.add('show');
  clearTimeout(state.toastTimer);
  state.toastTimer = setTimeout(() => toast.classList.remove('show'), 3200);
}

function escapeHtml(value = '') {
  return String(value).replace(/[&<>"']/g, (character) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[character]);
}

async function initialize() {
  if (location.protocol === 'file:') {
    $('#file-open-banner').classList.remove('hidden');
    $('#profile-name').textContent = 'App server not running';
    $('#profile-label').textContent = 'Start the local app first';
    document.querySelectorAll('#new-course-button, #welcome-create-button, #file-input, [data-artifact], #question-input, #delete-course-button')
      .forEach((control) => { control.disabled = true; });
    return;
  }
  try {
    const session = await api('/api/session');
    $('#profile-name').textContent = session.displayName;
    $('#profile-label').textContent = session.demoMode ? 'Local demo account' : 'U of T account';
    if (session.demoMode) $('#demo-banner').classList.remove('hidden');
    else await api('/api/csrf');
    await loadCourses();
  } catch (error) {
    $('#profile-name').textContent = 'Sign in required';
    $('#profile-label').textContent = 'U of T account';
    $('#sign-in-link').classList.remove('hidden');
    notify(error.message, true);
  }
}

async function loadCourses() {
  state.courses = await api('/api/courses');
  renderCourses();
  if (state.activeCourse) {
    state.activeCourse = state.courses.find((course) => course.id === state.activeCourse.id) || null;
  }
  if (state.activeCourse) await selectCourse(state.activeCourse, false);
  else if (state.courses.length) await selectCourse(state.courses[0], false);
  else showWelcome();
}

function renderCourses() {
  const list = $('#course-list');
  list.replaceChildren();
  for (const course of state.courses) {
    const entry = document.createElement('div'); entry.className = 'course-entry';
    const button = document.createElement('button');
    button.type = 'button';
    button.className = `course-nav ${state.activeCourse?.id === course.id ? 'active' : ''}`;
    button.setAttribute('aria-haspopup', 'menu');
    const symbol = document.createElement('span');
    symbol.className = 'course-symbol';
    symbol.textContent = (course.courseCode || course.title || 'C').slice(0, 1).toUpperCase();
    const name = document.createElement('span');
    name.className = 'course-name';
    name.textContent = course.courseCode ? `${course.courseCode} · ${course.title}` : course.title;
    button.append(symbol, name);
    button.addEventListener('click', () => selectCourse(course));
    button.addEventListener('contextmenu', (event) => { event.preventDefault(); openCourseMenu(course, event.clientX, event.clientY); });
    const more = document.createElement('button'); more.type = 'button'; more.className = 'course-more'; more.textContent = '•••';
    more.title = `Actions for ${course.title}`; more.setAttribute('aria-label', `Actions for ${course.title}`);
    more.addEventListener('click', (event) => { event.stopPropagation(); const rect = more.getBoundingClientRect(); openCourseMenu(course, rect.right, rect.bottom); });
    entry.append(button, more); list.append(entry);
  }
}

function openCourseMenu(course, x, y) {
  state.contextCourse = course;
  const menu = $('#course-context-menu'); menu.classList.remove('hidden');
  menu.style.left = `${Math.max(8, Math.min(x, innerWidth - 190))}px`;
  menu.style.top = `${Math.max(8, Math.min(y, innerHeight - 100))}px`;
  menu.querySelector('[data-course-action="rename"]').focus();
}
function closeCourseMenu() { $('#course-context-menu').classList.add('hidden'); }
function editCourse(course) {
  state.editingCourseId = course.id;
  $('#course-dialog-kicker').textContent = 'COURSE DETAILS'; $('#course-dialog-title').textContent = 'Rename course';
  $('#course-dialog-description').textContent = 'Update the name or details for this course space.';
  $('#course-submit-label').textContent = 'Save changes';
  $('#course-name').value = course.title; $('#course-code').value = course.courseCode || ''; $('#course-description').value = course.description || '';
  $('#course-dialog').showModal(); $('#course-name').focus();
}

function showWelcome() {
  state.activeCourse = null;
  $('#welcome-view').classList.remove('hidden');
  $('#course-view').classList.add('hidden');
  $('#breadcrumb-course').textContent = 'Welcome';
  renderCourses();
}

async function selectCourse(course, repaintNav = true) {
  state.activeCourse = course;
  $('#welcome-view').classList.add('hidden');
  $('#course-view').classList.remove('hidden');
  $('#course-title').textContent = course.title;
  $('#course-subtitle').textContent = [course.courseCode, course.description].filter(Boolean).join(' · ') || 'Your materials and study tools in one place.';
  $('#breadcrumb-course').textContent = course.courseCode || course.title;
  resetConversation();
  if (repaintNav) renderCourses();
  await Promise.all([loadMaterials(), loadArtifacts()]);
}

async function loadMaterials() {
  if (!state.activeCourse) return;
  const materials = await api(`/api/courses/${state.activeCourse.id}/materials`);
  $('#material-count').textContent = `${materials.length} ${materials.length === 1 ? 'file' : 'files'}`;
  const list = $('#material-list');
  list.replaceChildren();
  if (!materials.length) {
    const empty = document.createElement('div'); empty.className = 'empty-inline';
    empty.textContent = 'Upload your first course material to get started.'; list.append(empty); return;
  }
  for (const material of materials) {
    const row = document.createElement('div'); row.className = 'material-row';
    const extension = material.filename.split('.').pop().toUpperCase().slice(0, 4);
    const isMedia = ['MP3', 'WAV', 'M4A', 'MP4', 'MOV', 'WEBM', 'MPEG', 'MPGA'].includes(extension);
    const icon = document.createElement('span'); icon.className = `file-icon ${isMedia ? 'media' : ''}`; icon.textContent = isMedia ? '▶' : extension;
    const info = document.createElement('span'); info.className = 'file-info';
    const fileName = document.createElement('strong'); fileName.textContent = material.filename; fileName.title = material.filename;
    const detail = document.createElement('small'); detail.textContent = material.errorMessage || `${formatSize(material.sizeBytes)} · ${isMedia && material.status === 'AWAITING_TRANSCRIPTION_PROVIDER' ? 'Set AI_BASE_URL and AI_API_KEY, then retry transcription' : isMedia && material.status === 'PROCESSING' ? 'Transcribing with your configured AI provider' : 'Course material'}`;
    info.append(fileName, detail);
    const status = document.createElement('span'); status.className = `status-tag ${statusClass(material.status)}`; status.textContent = statusLabel(material.status);
    if (material.status !== 'READY' && material.status !== 'PROCESSING') {
      const retry = document.createElement('button'); retry.className = 'row-retry'; retry.type = 'button'; retry.textContent = 'Retry'; retry.title = 'Retry processing';
      retry.addEventListener('click', () => retryMaterial(material.id));
      row.append(icon, info, status, retry);
    } else row.append(icon, info, status);
    const remove = document.createElement('button'); remove.className = 'row-delete'; remove.type = 'button'; remove.title = 'Delete file'; remove.textContent = '×';
    remove.addEventListener('click', () => deleteMaterial(material.id));
    row.append(remove); list.append(row);
  }
}

function formatSize(bytes) { return bytes < 1024 * 1024 ? `${Math.max(1, Math.round(bytes / 1024))} KB` : `${(bytes / (1024 * 1024)).toFixed(1)} MB`; }
function statusClass(status) { return status === 'READY' ? 'ready' : status === 'FAILED' ? 'failed' : 'processing'; }
function statusLabel(status) { return ({ PROCESSING: 'PROCESSING', READY: 'READY', FAILED: 'FAILED', AWAITING_TRANSCRIPTION_PROVIDER: 'NEEDS SETUP' })[status] || status; }

async function handleFiles(files) {
  if (!state.activeCourse || !files.length) return;
  for (const file of files) {
    const form = new FormData(); form.append('file', file);
    try {
      await api(`/api/courses/${state.activeCourse.id}/materials`, { method: 'POST', body: form });
      notify(`${file.name} added to this course.`);
    } catch (error) { notify(`${file.name}: ${error.message}`, true); }
  }
  $('#file-input').value = '';
  await loadMaterials();
}

async function deleteMaterial(id) {
  if (!confirm('Delete this file and its indexed course content?')) return;
  try { await api(`/api/materials/${id}`, { method: 'DELETE' }); notify('Course material deleted.'); await loadMaterials(); }
  catch (error) { notify(error.message, true); }
}

async function retryMaterial(id) {
  try { await api(`/api/materials/${id}/retry`, { method: 'POST' }); notify('Processing started.'); await loadMaterials(); }
  catch (error) { notify(error.message, true); }
}

async function loadArtifacts() {
  if (!state.activeCourse) return;
  const artifacts = await api(`/api/courses/${state.activeCourse.id}/artifacts`);
  const list = $('#artifact-list'); list.replaceChildren();
  for (const artifact of artifacts) {
    const item = document.createElement('button'); item.type = 'button'; item.className = 'artifact-item';
    const title = document.createElement('strong'); title.textContent = artifact.title;
    const detail = document.createElement('small'); detail.textContent = `${artifact.type.replace('-', ' ')} · ${new Date(artifact.createdAt).toLocaleDateString()}`;
    item.append(title, detail); item.addEventListener('click', () => showArtifact(artifact)); list.append(item);
  }
}

function showArtifact(artifact) {
  if (artifact.type === 'flashcards' || artifact.type === 'quiz') {
    openStudyMode(artifact);
    return;
  }
  const message = document.createElement('div'); message.className = 'answer-card';
  const body = document.createElement('p'); body.className = 'artifact-text'; body.textContent = artifact.content;
  message.append(body); $('#chat-messages').append(message); $('#chat-messages').scrollTop = $('#chat-messages').scrollHeight;
  notify(`${artifact.title} opened in the conversation.`);
}

function openStudyMode(artifact) {
  try {
    const content = JSON.parse(artifact.content);
    const items = artifact.type === 'flashcards' ? content.cards : content.questions;
    if (!Array.isArray(items) || !items.length) throw new Error('Empty study set');
    state.activeStudySet = { type: artifact.type, title: artifact.title, items };
    state.studyIndex = 0; state.answerRevealed = false;
    $('#study-dialog-kicker').textContent = artifact.type === 'flashcards' ? 'FLASHCARD PRACTICE' : 'PRACTICE QUIZ';
    $('#study-dialog-title').textContent = artifact.title;
    $('#study-dialog').showModal(); renderStudyItem();
  } catch {
    const message = document.createElement('div'); message.className = 'answer-card';
    const title = document.createElement('strong'); title.textContent = artifact.title;
    const body = document.createElement('p'); body.className = 'artifact-text'; body.textContent = artifact.content;
    message.append(title, body); $('#chat-messages').append(message); $('#chat-messages').scrollTop = $('#chat-messages').scrollHeight;
    notify('This saved set uses the previous text format.');
  }
}

function renderStudyItem() {
  const set = state.activeStudySet; if (!set) return;
  const item = set.items[state.studyIndex];
  $('#study-progress').textContent = `${set.type === 'flashcards' ? 'Card' : 'Question'} ${state.studyIndex + 1} of ${set.items.length}`;
  $('#study-prompt').textContent = item.question || 'Study prompt';
  $('#study-answer').replaceChildren(); $('#study-answer').classList.toggle('hidden', !state.answerRevealed);
  $('#quiz-response').value = ''; $('#quiz-response').classList.toggle('hidden', set.type !== 'quiz');
  $('#study-previous').classList.toggle('hidden', set.items.length < 2);
  $('#study-next').textContent = state.studyIndex === set.items.length - 1 ? 'Finish ✓' : 'Next →';
  $('#study-reveal').classList.toggle('hidden', state.answerRevealed);
  if (state.answerRevealed) {
    const label = document.createElement('strong'); label.textContent = set.type === 'quiz' ? 'Answer key' : 'Answer';
    const answer = document.createElement('p'); answer.textContent = item.answer || 'No answer provided.';
    $('#study-answer').append(label, answer);
    if (item.explanation) { const explanation = document.createElement('p'); explanation.className = 'study-explanation'; explanation.textContent = item.explanation; $('#study-answer').append(explanation); }
    if (item.source) { const source = document.createElement('small'); source.textContent = `Source: ${item.source}`; $('#study-answer').append(source); }
  }
}

function revealStudyAnswer() { state.answerRevealed = true; renderStudyItem(); }
function moveStudyItem(direction) {
  if (!state.activeStudySet) return;
  const count = state.activeStudySet.items.length;
  if (direction > 0 && state.studyIndex === count - 1) { $('#study-dialog').close(); state.activeStudySet = null; notify('Study set completed.'); return; }
  state.studyIndex = (state.studyIndex + direction + count) % count;
  state.answerRevealed = false; renderStudyItem();
}

function resetConversation() {
  const messages = $('#chat-messages'); messages.replaceChildren();
  const welcome = document.createElement('div'); welcome.className = 'assistant-message';
  const avatar = document.createElement('div'); avatar.className = 'assistant-avatar'; avatar.textContent = '✦';
  const content = document.createElement('div'); content.className = 'message-content';
  const title = document.createElement('strong'); title.textContent = 'Study Companion';
  const intro = document.createElement('p'); intro.textContent = 'Hi! Ask me anything about the materials in this course. I’ll point you to the relevant pages or slides.';
  const chips = document.createElement('div'); chips.className = 'prompt-chips';
  for (const prompt of ['What are the key concepts?', 'Help me review this week']) {
    const button = document.createElement('button'); button.type = 'button'; button.textContent = prompt;
    button.addEventListener('click', () => askQuestion(prompt)); chips.append(button);
  }
  content.append(title, intro, chips); welcome.append(avatar, content); messages.append(welcome);
}

async function askQuestion(question) {
  if (!state.activeCourse || !question.trim()) return;
  const messages = $('#chat-messages');
  const user = document.createElement('div'); user.className = 'user-message';
  const userText = document.createElement('span'); userText.textContent = question; user.append(userText); messages.append(user);
  const waiting = document.createElement('div'); waiting.className = 'answer-card';
  const waitingText = document.createElement('p'); waitingText.textContent = 'Searching your course materials…'; waiting.append(waitingText); messages.append(waiting);
  messages.scrollTop = messages.scrollHeight; $('#question-input').value = '';
  try {
    const answer = await api(`/api/courses/${state.activeCourse.id}/questions`, {
      method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ question })
    });
    waiting.replaceChildren();
    const paragraph = document.createElement('p'); paragraph.textContent = answer.answer; waiting.append(paragraph);
    const mode = document.createElement('div'); mode.className = 'answer-mode';
    mode.textContent = answer.aiGenerated ? 'AI response · grounded in course sources' : 'Source search · configure an approved AI provider for synthesized answers'; waiting.append(mode);
    if (answer.citations?.length) {
      const citationList = document.createElement('div'); citationList.className = 'citation-list';
      for (const citation of answer.citations) {
        const source = document.createElement('div'); source.className = 'citation';
        const name = document.createElement('strong'); name.textContent = `${citation.filename} · ${citation.location}`;
        const excerpt = document.createElement('small'); excerpt.textContent = citation.excerpt;
        source.append(name, excerpt); citationList.append(source);
      }
      waiting.append(citationList);
    }
  } catch (error) { waitingText.textContent = error.message; waiting.classList.add('error'); }
  messages.scrollTop = messages.scrollHeight;
}

async function createArtifact(type) {
  if (!state.activeCourse) return;
  try {
    const artifact = await api(`/api/courses/${state.activeCourse.id}/artifacts`, {
      method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ type })
    });
    await loadArtifacts(); showArtifact(artifact);
  } catch (error) { notify(error.message, true); }
}

function openCourseDialog() {
  state.editingCourseId = null;
  $('#course-form').reset(); resetCourseDialog();
  $('#course-dialog').showModal(); $('#course-name').focus();
}

async function submitCourse(event) {
  event.preventDefault();
  const form = new FormData(event.currentTarget);
  const request = Object.fromEntries(form.entries());
  try {
    const editing = Boolean(state.editingCourseId);
    const course = await api(editing ? `/api/courses/${state.editingCourseId}` : '/api/courses', { method: editing ? 'PUT' : 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(request) });
    $('#course-dialog').close(); event.currentTarget.reset(); state.editingCourseId = null;
    if (editing) { state.courses = state.courses.map((item) => item.id === course.id ? course : item); await selectCourse(course); notify('Course details updated.'); }
    else { state.courses.unshift(course); await selectCourse(course); notify('Your course space is ready.'); }
    resetCourseDialog(); renderCourses();
  } catch (error) { notify(error.message, true); }
}

function resetCourseDialog() {
  state.editingCourseId = null;
  $('#course-dialog-kicker').textContent = 'START A NEW SPACE'; $('#course-dialog-title').textContent = 'Create a course';
  $('#course-dialog-description').textContent = 'Keep the materials and study tools for one course together.';
  $('#course-submit-label').textContent = 'Create course space';
}

async function deleteCourse() {
  if (!state.activeCourse || !confirm(`Delete ${state.activeCourse.title} and all its files, notes, and study sets? This cannot be undone.`)) return;
  try { await api(`/api/courses/${state.activeCourse.id}`, { method: 'DELETE' }); state.activeCourse = null; await loadCourses(); notify('Course space deleted.'); }
  catch (error) { notify(error.message, true); }
}

async function deleteCourseById(course) {
  closeCourseMenu();
  if (!confirm(`Delete ${course.title} and all its files, notes, and study sets? This cannot be undone.`)) return;
  try {
    await api(`/api/courses/${course.id}`, { method: 'DELETE' });
    if (state.activeCourse?.id === course.id) state.activeCourse = null;
    await loadCourses(); notify('Course space deleted.');
  } catch (error) { notify(error.message, true); }
}

function wireEvents() {
  $('#new-course-button').addEventListener('click', openCourseDialog);
  $('#welcome-create-button').addEventListener('click', openCourseDialog);
  $('.dialog-close').addEventListener('click', () => $('#course-dialog').close());
  $('#course-dialog').addEventListener('close', resetCourseDialog);
  $('#study-dialog-close').addEventListener('click', () => $('#study-dialog').close());
  $('#study-dialog').addEventListener('close', () => { state.activeStudySet = null; });
  $('#study-reveal').addEventListener('click', revealStudyAnswer);
  $('#study-next').addEventListener('click', () => moveStudyItem(1));
  $('#study-previous').addEventListener('click', () => moveStudyItem(-1));
  $('#course-form').addEventListener('submit', submitCourse);
  $('#question-form').addEventListener('submit', (event) => { event.preventDefault(); askQuestion($('#question-input').value); });
  $('#delete-course-button').addEventListener('click', deleteCourse);
  $('#course-context-menu').addEventListener('click', (event) => {
    const action = event.target.closest('[data-course-action]')?.dataset.courseAction; const course = state.contextCourse;
    closeCourseMenu(); if (!course || !action) return;
    if (action === 'rename') editCourse(course);
    if (action === 'delete') deleteCourseById(course);
  });
  document.addEventListener('click', (event) => { if (!event.target.closest('#course-context-menu, .course-more')) closeCourseMenu(); });
  document.addEventListener('keydown', (event) => { if (event.key === 'Escape') closeCourseMenu(); });
  $('#file-input').addEventListener('change', (event) => handleFiles([...event.target.files]));
  document.querySelectorAll('[data-artifact]').forEach((button) => button.addEventListener('click', () => createArtifact(button.dataset.artifact)));
  const zone = $('#drop-zone');
  for (const eventName of ['dragenter', 'dragover']) zone.addEventListener(eventName, (event) => { event.preventDefault(); zone.classList.add('dragging'); });
  for (const eventName of ['dragleave', 'drop']) zone.addEventListener(eventName, (event) => { event.preventDefault(); zone.classList.remove('dragging'); });
  zone.addEventListener('drop', (event) => handleFiles([...event.dataTransfer.files]));
}

wireEvents();
initialize();
setInterval(() => { if (state.activeCourse && document.visibilityState === 'visible') loadMaterials().catch(() => {}); }, 5000);
