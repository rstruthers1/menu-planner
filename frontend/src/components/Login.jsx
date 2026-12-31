import { useState } from 'react';
import {
    Box, Button, FormControl, FormLabel, Heading, Input, Text, VStack,
} from '@chakra-ui/react';

function Login({ onLogin }) {
    const [form, setForm] = useState({ email: '', password: '' });
    const [error, setError] = useState('');
    const [loading, setLoading] = useState(false);

    const handleChange = e => setForm(f => ({ ...f, [e.target.name]: e.target.value }));

    const handleSubmit = async e => {
        e.preventDefault();
        setError('');
        setLoading(true);
        try {
            const r = await fetch('/api/auth/login', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(form),
            });
            if (!r.ok) {
                const problem = await r.json().catch(() => ({}));
                setError(problem.message || 'Something went wrong');
                return;
            }
            const data = await r.json();
            onLogin(data.token, { name: data.name, householdName: data.householdName });
        } catch {
            setError('Could not connect to server');
        } finally {
            setLoading(false);
        }
    };

    return (
        <Box maxW="360px" mx="auto" mt={16} p={8} borderWidth="1px" borderRadius="lg" shadow="sm">
            <Heading size="md" mb={6}>Sign in</Heading>
            <form onSubmit={handleSubmit}>
                <VStack spacing={4}>
                    <FormControl isRequired>
                        <FormLabel>Email</FormLabel>
                        <Input name="email" type="email" value={form.email} onChange={handleChange} autoFocus />
                    </FormControl>
                    <FormControl isRequired>
                        <FormLabel>Password</FormLabel>
                        <Input name="password" type="password" value={form.password} onChange={handleChange} />
                    </FormControl>
                    {error && <Text color="red.500" fontSize="sm" alignSelf="flex-start">{error}</Text>}
                    <Button type="submit" colorScheme="green" width="full" isLoading={loading}>
                        Sign in
                    </Button>
                </VStack>
            </form>
        </Box>
    );
}

export default Login;