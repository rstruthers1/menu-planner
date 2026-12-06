import { useEffect, useState } from 'react';
import {
    Box, Button, Collapse, HStack, Spinner, Text, Textarea, VStack, useDisclosure,
} from '@chakra-ui/react';
import { authFetch } from '../utils/api';

const DEFAULT_PROMPT = 'Suggest meals for the week based on predicted weather and our previous history';

const RULES_PLACEHOLDER = `One rule per line, e.g.
Monday is meatless.
Saturday is leftovers or deli — don't plan a meal.
Slow cooker meals must be planned at least a day ahead.`;

function WeekHelper({ weekStart, weather, entries, toDateStr, onSuggestions }) {
    const [prompt, setPrompt] = useState('');
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState('');
    const [rules, setRules] = useState('');
    const [savedRules, setSavedRules] = useState('');
    const [rulesStatus, setRulesStatus] = useState('');
    const { isOpen: rulesOpen, onToggle: toggleRules } = useDisclosure();

    useEffect(() => {
        authFetch('/api/household/rules')
            .then(r => r.ok ? r.json() : { rules: '' })
            .then(data => { setRules(data.rules); setSavedRules(data.rules); })
            .catch(console.error);
    }, []);

    const handleSaveRules = () => {
        setRulesStatus('Saving…');
        authFetch('/api/household/rules', {
            method: 'PUT',
            body: JSON.stringify({ rules }),
        })
            .then(r => {
                if (!r.ok) throw new Error('Request failed');
                return r.json();
            })
            .then(data => { setRules(data.rules); setSavedRules(data.rules); setRulesStatus('Saved'); })
            .catch(() => setRulesStatus('Could not save rules'));
    };

    const ruleCount = savedRules.split('\n').filter(l => l.trim()).length;

    const handleSuggest = () => {
        setLoading(true);
        setError('');

        const weatherMap = {};
        Array.from({ length: 7 }, (_, i) => {
            const d = new Date(weekStart);
            d.setDate(d.getDate() + i);
            const dateStr = toDateStr(d);
            if (weather[dateStr]) weatherMap[dateStr] = weather[dateStr];
        });

        const existingMeals = {};
        entries.forEach(e => {
            if (e.mealName) existingMeals[e.mealDate] = e.mealName;
        });

        authFetch('/api/suggest-meals', {
            method: 'POST',
            body: JSON.stringify({
                weekStart: toDateStr(weekStart),
                prompt: prompt.trim() || DEFAULT_PROMPT,
                weather: weatherMap,
                existingMeals,
                targetDate: null,
            }),
        })
            .then(r => {
                if (!r.ok) throw new Error('Request failed');
                return r.json();
            })
            .then(suggestions => {
                onSuggestions(suggestions);
            })
            .catch(() => setError('Could not get suggestions. Check that ANTHROPIC_API_KEY is set.'))
            .finally(() => setLoading(false));
    };

    return (
        <Box mb={5} p={4} bg="purple.50" borderRadius="lg" borderWidth="1px" borderColor="purple.100">
            <Text fontSize="sm" fontWeight="semibold" color="purple.700" mb={2}>
                Need help planning?
            </Text>
            <Text fontSize="xs" color="purple.500" mb={3}>
                Optionally describe your week, or just click Suggest to use weather and history. Empty days will be filled in.
            </Text>
            <VStack align="stretch" spacing={2}>
                <Textarea
                    value={prompt}
                    onChange={e => setPrompt(e.target.value)}
                    placeholder={DEFAULT_PROMPT}
                    size="sm"
                    rows={2}
                    resize="none"
                    bg="white"
                    borderColor="purple.200"
                    _focus={{ borderColor: 'purple.400', boxShadow: 'none' }}
                    onKeyDown={e => { if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); handleSuggest(); } }}
                />
                <HStack>
                    <Button
                        size="sm"
                        colorScheme="purple"
                        onClick={handleSuggest}
                        isLoading={loading}
                        spinner={<Spinner size="xs" />}
                    >
                        Suggest meals
                    </Button>
                    {error && <Text fontSize="xs" color="red.500">{error}</Text>}
                </HStack>
                <Button size="xs" variant="link" colorScheme="purple" alignSelf="flex-start" onClick={toggleRules}>
                    {rulesOpen ? '▾' : '▸'} Household rules {ruleCount > 0 && `(${ruleCount})`}
                </Button>
                <Collapse in={rulesOpen} animateOpacity>
                    <VStack align="stretch" spacing={2}>
                        <Text fontSize="xs" color="purple.500">
                            Applied to every AI suggestion, for the week and for single days.
                        </Text>
                        <Textarea
                            value={rules}
                            onChange={e => { setRules(e.target.value); setRulesStatus(''); }}
                            placeholder={RULES_PLACEHOLDER}
                            size="sm"
                            rows={8}
                            bg="white"
                            borderColor="purple.200"
                            _focus={{ borderColor: 'purple.400', boxShadow: 'none' }}
                        />
                        <HStack>
                            <Button size="xs" colorScheme="purple" variant="outline"
                                    onClick={handleSaveRules} isDisabled={rules === savedRules}>
                                Save rules
                            </Button>
                            {rulesStatus && <Text fontSize="xs" color="purple.500">{rulesStatus}</Text>}
                        </HStack>
                    </VStack>
                </Collapse>
            </VStack>
        </Box>
    );
}

export default WeekHelper;
