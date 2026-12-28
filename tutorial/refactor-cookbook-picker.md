# Refactor: One Shared CookbookPicker

**The problem:** IntelliJ flagged a 41-line duplicated code fragment. The Cookbook picker (the dropdown, the **+**
button, and the "new cookbook name" box) is copy-pasted in two files:

- `frontend/src/components/RecipeDialog.jsx` (around lines 434–474)
- `frontend/src/components/MealDetailModal.jsx` (around lines 260–303)

It's not only the 41 lines of JSX. Each file *also* has its own copy of three `useState` lines, two reset lines, and a ~
25-line `handleCreateCookbook` function. All of it is duplicated.

**The fix:** move all of it into one new component, `CookbookPicker.jsx`, and use that in both places. It's the same
idea as `IngredientRows.jsx` and `TagInput.jsx`, which you already have.

**This is a refactor:** the app should look and behave *exactly* the same afterward. Only the code's shape changes.

| Step | What                            | Time   |
|------|---------------------------------|--------|
| 0    | Commit your current work first  | 2 min  |
| 1    | Create `CookbookPicker.jsx`     | 10 min |
| 2    | Use it in `RecipeDialog.jsx`    | 10 min |
| 3    | Use it in `MealDetailModal.jsx` | 10 min |
| 4    | Lint and try it                 | 5 min  |

---

## Step 0: Commit first (recommended)

Commit the paste-recipe-text + Swagger work *before* starting this. Then:

- this refactor gets its own commit with its own message, and
- if the refactor goes sideways, you can throw it away (IntelliJ: **Rollback**) without losing the paste-recipe work.

Keeping "new feature" and "tidy-up" in separate commits is a good habit in general.

---

## Step 1: Create the component

Create a new file: `frontend/src/components/CookbookPicker.jsx`

```jsx
import {useState} from 'react';
import {Button, FormControl, FormHelperText, FormLabel, HStack, Input, Select, useToast} from '@chakra-ui/react';
import {authFetch} from '../utils/api';

export default function CookbookPicker({cookbooks, value, onChange, onCreated}) {
    const [adding, setAdding] = useState(false);
    const [newName, setNewName] = useState('');
    const [saving, setSaving] = useState(false);
    const toast = useToast();

    const handleCreate = async () => {
        if (!newName.trim()) return;
        setSaving(true);
        try {
            const r = await authFetch('/api/cookbooks', {
                method: 'POST',
                body: JSON.stringify({name: newName.trim()}),
            });
            if (!r.ok) {
                const text = await r.text().catch(() => '');
                let msg = text;
                try {
                    msg = JSON.parse(text).message || text;
                } catch { /* raw */
                }
                toast({
                    title: 'Could not create cookbook',
                    description: msg,
                    status: 'error',
                    duration: 4000,
                    isClosable: true
                });
                return;
            }
            const saved = await r.json();
            onCreated(saved);
            onChange(String(saved.id));
            setNewName('');
            setAdding(false);
        } catch {
            toast({title: 'Could not create cookbook', status: 'error', duration: 3000, isClosable: true});
        } finally {
            setSaving(false);
        }
    };

    return (
        <FormControl>
            <FormLabel fontSize="sm">Cookbook — optional</FormLabel>
            {adding ? (
                <HStack>
                    <Input
                        size="sm"
                        placeholder="Cookbook name…"
                        value={newName}
                        onChange={e => setNewName(e.target.value)}
                        autoFocus
                        onKeyDown={e => {
                            if (e.key === 'Enter') {
                                e.preventDefault();
                                handleCreate();
                            }
                            if (e.key === 'Escape') setAdding(false);
                        }}
                    />
                    <Button size="sm" colorScheme="green" onClick={handleCreate} isLoading={saving} flexShrink={0}>
                        Create
                    </Button>
                    <Button size="sm" variant="ghost" onClick={() => setAdding(false)} flexShrink={0}>
                        Cancel
                    </Button>
                </HStack>
            ) : (
                <HStack>
                    <Select
                        value={value}
                        onChange={e => onChange(e.target.value)}
                        size="sm"
                        placeholder="No cookbook"
                    >
                        {cookbooks.map(cb => (
                            <option key={cb.id} value={cb.id}>
                                {cb.name}{cb.global ? ' ✦' : ''}
                            </option>
                        ))}
                    </Select>
                    <Button size="sm" variant="outline" onClick={() => setAdding(true)} flexShrink={0}
                            title="Add new cookbook">
                        +
                    </Button>
                </HStack>
            )}
            <FormHelperText fontSize="xs" mt={1}>✦ = global cookbook</FormHelperText>
        </FormControl>
    );
}
```

**The four props are the component's "contract" with whoever uses it:**

| Prop                  | What the parent gives it                                                         |
|-----------------------|----------------------------------------------------------------------------------|
| `cookbooks`           | the list to show in the dropdown                                                 |
| `value`               | the selected cookbook id (a string, `''` for none)                               |
| `onChange(id)`        | called when the selection changes, including right after creating a new cookbook |
| `onCreated(cookbook)` | called with the newly saved cookbook, so the parent can add it to its list       |

**What moved inside:** the "am I adding a new one?" state, the typed name, the saving spinner, and the POST to
`/api/cookbooks`. The parents don't need to know about any of that anymore. That's the real win: each parent gets
simpler, not just shorter.

**Why `onCreated` is separate from `onChange`:** the two parents keep their cookbook list in different places.
`RecipeDialog` gets it from *its* parent (via `onCookbookCreated`), while `MealDetailModal` keeps its own list. The
picker doesn't care which. It just says "here's a new one" and lets each parent handle it.

**Checkpoint:** the file saves with no red underlines. Nothing uses it yet, so the app is unchanged.

---

## Step 2: Use it in `RecipeDialog.jsx`

### 2a. Import it

Near the top, next to `import TagInput from './TagInput';`, add:

```jsx
import CookbookPicker from './CookbookPicker';
```

### 2b. Delete the old state (around lines 46–48)

```jsx
    const [addingCookbook, setAddingCookbook] = useState(false);
const [newCookbookName, setNewCookbookName] = useState('');
const [savingCookbook, setSavingCookbook] = useState(false);
```

### 2c. Delete the two reset lines inside the `useEffect` (around lines 66–67)

```jsx
        setAddingCookbook(false);
setNewCookbookName('');
```

These used to reset the "adding" box when the dialog reopened. You don't need them anymore: Chakra's `Modal` removes its
contents when it closes, so the picker starts fresh each time it opens.

### 2d. Delete the whole `handleCreateCookbook` function (around lines 122–147)

From `const handleCreateCookbook = async () => {` down to its closing `};`.

### 2e. Replace the JSX

Find the block that starts with:

```jsx
                            <FormControl>
    <FormLabel fontSize="sm">Cookbook — optional</FormLabel>
```

and ends with:

```jsx
                                <FormHelperText fontSize="xs" mt={1}>✦ = global cookbook</FormHelperText>
</FormControl>
```

Select that whole block (about 41 lines) and replace it with:

```jsx
                            <CookbookPicker
    cookbooks={cookbooks}
    value={form.cookbookId}
    onChange={id => setForm(f => ({...f, cookbookId: id}))}
    onCreated={onCookbookCreated}
/>
```

**Tip:** in IntelliJ, click just after the opening `<FormControl>`, then press **Ctrl+Shift+M** to jump to the matching
closing tag. Or collapse the block with the little **−** in the gutter, select the collapsed line, and paste over it.

**Checkpoint:** no red underlines. If IntelliJ greys out an import like `FormHelperText` or `Select` as unused, check
before deleting it. In this file they're still used elsewhere, so they should stay.

---

## Step 3: Use it in `MealDetailModal.jsx`

Same moves, slightly different parent.

### 3a. Import it

Below `import IngredientRows from './IngredientRows';`, add:

```jsx
import CookbookPicker from './CookbookPicker';
```

### 3b. Delete the old state (around lines 25–27)

Delete the `addingCookbook`, `newCookbookName` and `savingCookbook` lines. **Keep** line 24,
`const [cookbooks, setCookbooks] = useState([]);`, because this file still owns its cookbook list.

### 3c. Delete the two reset lines in the `useEffect` (around lines 34–35)

```jsx
        setAddingCookbook(false);
setNewCookbookName('');
```

### 3d. Replace `handleCreateCookbook` with a tiny function

Delete the whole `handleCreateCookbook` function (around lines 69–97), and put this in its place:

```jsx
    const handleCookbookCreated = (saved) => {
    setCookbooks(prev => [...prev, saved].sort((a, b) => {
        if (a.global !== b.global) return a.global ? 1 : -1;
        return a.name.localeCompare(b.name);
    }));
};
```

That's the only part that was actually *different* between the two files: this one sorts the new cookbook into its own
list. Everything else was identical, and it now lives in the picker.

### 3e. Replace the JSX

Same as step 2e: replace the `<FormControl>` … `✦ = global cookbook` … `</FormControl>` block with:

```jsx
                            <CookbookPicker
    cookbooks={cookbooks}
    value={form.cookbookId}
    onChange={id => setForm(f => ({...f, cookbookId: id}))}
    onCreated={handleCookbookCreated}
/>
```

---

## Step 4: Lint and try it

### Lint

In a terminal:

```
cd frontend
npx eslint src/components/CookbookPicker.jsx src/components/RecipeDialog.jsx src/components/MealDetailModal.jsx
```

**Checkpoint:** no output means clean. If it says something like `'addingCookbook' is not defined`, there's a leftover
use of an old variable. Search the file for it (**Ctrl+F**) and remove it.

### Try it in the browser

Test the picker in **both** places, because that's the point of the refactor:

1. **Recipe dialog:** open **Add recipe** (or edit one).
    - Pick a cookbook from the dropdown, and it sticks.
    - Click **+**, type a name, press **Enter**. The new cookbook appears and is selected.
    - Click **+**, then **Cancel** (or press **Escape**), and you're back to the dropdown.
2. **Meal detail:** open a meal from the library and do the same three checks.
3. **Save** one of them and reopen it. The cookbook choice was kept.

If you create test cookbooks, you can delete them afterwards in the Cookbooks manager.

### Commit

Use a message like:

```
Extract shared CookbookPicker component

RecipeDialog and MealDetailModal had identical copies of the cookbook
dropdown, "+ new cookbook" form, and create-cookbook request. Both now
use CookbookPicker; behavior is unchanged.
```

---

## Not included: `AddMealModal.jsx`

`AddMealModal.jsx` also has a cookbook dropdown, but a simpler one: no **+** button, so you can't create a cookbook from
there. IntelliJ didn't flag it because it's shorter.

You *could* make it use `CookbookPicker` too, which would add the **+** button to that screen. That's a small **behavior
change**, though, not a pure refactor, so it's better as its own separate step if you want it.
