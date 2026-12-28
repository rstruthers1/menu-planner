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