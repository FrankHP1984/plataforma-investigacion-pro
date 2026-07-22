## Testing paralelo (test-writer / test-reviewer)

Cuando se pida generar o actualizar tests a partir de `testing/manifest.json`:
- Lanza un subagente test-writer por cada entrada del manifest, EN PARALELO,
  en tandas de máximo 5-6 simultáneos (no más, para evitar throttling en
  el plan de suscripción de Claude Code).
- Cada subagente recibe module, experiment_type, spec_path y base_url de
  esa entrada del manifest.
- Si van a escribir tests al mismo tiempo, dale a cada subagente su propio
  git worktree para que no se pisen los archivos.
- Cuando una tanda completa termine, lanza UNA sola vez el subagente
  test-reviewer antes de pasar a la siguiente tanda. No lo lances en
  paralelo consigo mismo ni a mitad de una tanda de test-writer.
